package com.quitmate.notice.service.impl;

import com.quitmate.expo.event.PushNotificationEvent;
import com.quitmate.firebase.request.SendFirebaseServiceRequest;
import com.quitmate.global.exception.QuitmateException;
import com.quitmate.notice.entity.Notice;
import com.quitmate.notice.enums.NoticePushStatus;
import com.quitmate.notice.html.NoticeHtmlSanitizer;
import com.quitmate.notice.repository.NoticeRepository;
import com.quitmate.notice.service.NoticeService;
import com.quitmate.notice.service.request.NoticeCreateServiceRequest;
import com.quitmate.notice.service.request.NoticeUpdateServiceRequest;
import com.quitmate.notice.service.response.NoticeCreateResponse;
import com.quitmate.notice.service.response.NoticeImageUploadResponse;
import com.quitmate.notice.service.response.NoticeUpdateResponse;
import com.quitmate.storage.enums.BucketKind;
import com.quitmate.storage.service.S3StorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class NoticeServiceImpl implements NoticeService {

    private static final String UNKNOWN_NOTICE = "해당 공지사항은 존재하지 않습니다.";

    private static final int CONTENT_HTML_MAX_LENGTH = 200_000;
    // 이미지만 있는 서식 본문의 글자 버전(푸시·옛 앱 표시용)
    private static final String IMAGE_ONLY_CONTENT = "이미지를 포함한 공지입니다.";

    private final ApplicationEventPublisher eventPublisher;

    private final NoticeRepository noticeRepository;
    private final NoticePushRequestFactory noticePushRequestFactory;
    private final AdPushQuietHours adPushQuietHours;
    private final S3StorageService s3StorageService;

    /**
     * 공지를 등록하고 푸시를 보낸다. 야간(20:00~08:00)에 등록한 이벤트 공지는 푸시를 보류하고(DEFERRED),
     * 다음 08:00 이후 {@link DeferredNoticePushSender} 가 그때의 최신 제목·내용·대상으로 보낸다(KAN-109).
     */
    @Override
    public NoticeCreateResponse createNotice(NoticeCreateServiceRequest request) {
        LocalDateTime now = adPushQuietHours.now();
        RichContent rich = resolveContent(request.getContent(), request.getContentHtml(), null);
        Notice notice = Notice.builder()
                .type(request.getType())
                .title(request.getTitle())
                .content(rich.content())
                .contentHtml(rich.contentHtml())
                .build();

        if (notice.getType().isAdvertising() && adPushQuietHours.isQuiet(now)) {
            LocalDateTime scheduledAt = adPushQuietHours.nextSendableAt(now);
            notice.deferPush(scheduledAt);
            noticeRepository.save(notice);
            log.info("야간 이벤트 공지 - 광고 푸시 보류, noticeId: {}, 보낼 시각: {}", notice.getId(), scheduledAt);
            return NoticeCreateResponse.createResponse(notice, AdPushCopy.deferredPushReason(scheduledAt));
        }

        notice.markPushSent(now);
        noticeRepository.save(notice);
        List<SendFirebaseServiceRequest> pushRequests = noticePushRequestFactory.create(notice);
        if (!pushRequests.isEmpty()) {
            eventPublisher.publishEvent(new PushNotificationEvent(pushRequests));
        }
        return NoticeCreateResponse.createResponse(notice);
    }

    private record RichContent(String content, String contentHtml) {
    }

    /**
     * 글자 본문(content)과 서식 본문(contentHtml)을 저장할 값으로 만든다(KAN-174).
     * - contentHtml 이 있으면: 정리(sanitize)해 저장하고, content 는 그 글자 버전으로 덮어쓴다.
     * - contentHtml 이 null(옛 관리자 웹): content 만 받고, 서식 본문은 기존 값(수정 시)을 그대로 둔다.
     * - contentHtml 이 빈 문자열: 서식 본문을 지우고 content 만 쓴다(서식 해제).
     */
    private RichContent resolveContent(String content, String contentHtml, String existingContentHtml) {
        if (contentHtml == null) {
            requireContent(content);
            return new RichContent(content, existingContentHtml);
        }
        if (contentHtml.isBlank()) {
            requireContent(content);
            return new RichContent(content, null);
        }
        if (contentHtml.length() > CONTENT_HTML_MAX_LENGTH) {
            throw new QuitmateException("서식 본문이 너무 큽니다. (최대 " + CONTENT_HTML_MAX_LENGTH + "자)");
        }
        String cleaned = NoticeHtmlSanitizer.sanitize(contentHtml);
        String plain = NoticeHtmlSanitizer.toPlainText(cleaned);
        if (plain.isBlank()) {
            if (!NoticeHtmlSanitizer.hasImage(cleaned)) {
                throw new QuitmateException("내용은 필수입니다.");
            }
            plain = IMAGE_ONLY_CONTENT;
        }
        return new RichContent(plain, cleaned);
    }

    private void requireContent(String content) {
        if (content == null || content.isBlank()) {
            throw new QuitmateException("내용은 필수입니다.");
        }
    }

    /**
     * 공지를 고친다. 푸시를 보류한 공지는 보낼 때 고친 제목·내용·유형으로 보낸다. 이미 보낸 푸시는 다시 보내지 않는다.
     */
    @Override
    public NoticeUpdateResponse updateNotice(NoticeUpdateServiceRequest request) {
        Notice notice = noticeRepository.findById(request.getId())
                .orElseThrow(() -> new QuitmateException(UNKNOWN_NOTICE));

        RichContent rich = resolveContent(request.getContent(), request.getContentHtml(), notice.getContentHtml());
        notice.update(request.getType(), request.getTitle(), rich.content(), rich.contentHtml());
        return NoticeUpdateResponse.createResponse(notice);
    }

    /**
     * 공지를 지운다. 아직 보내지 않은 보류 푸시는 취소한다(CANCELED).
     */
    @Override
    public void deleteNotice(Long id) {
        Notice notice = noticeRepository.findById(id)
                .orElseThrow(() -> new QuitmateException(UNKNOWN_NOTICE));

        notice.delete();
        if (noticeRepository.changePushStatus(id, NoticePushStatus.DEFERRED, NoticePushStatus.CANCELED) == 1) {
            log.info("보류한 공지 푸시 취소(공지 삭제) - noticeId: {}", id);
        }
    }

    @Override
    public NoticeImageUploadResponse uploadNoticeImage(MultipartFile file) {
        String key = s3StorageService.upload(file, BucketKind.NOTICE);
        return NoticeImageUploadResponse.builder()
                .key(key)
                .url(s3StorageService.createPresignedUrl(key, BucketKind.NOTICE))
                .build();
    }
}
