package com.quitmate.challenge.challange.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quitmate.global.jwt.JwtTokenGenerator;
import com.quitmate.global.jwt.dto.LoginUserInfo;
import com.quitmate.user.users.entity.User;
import com.quitmate.user.users.entity.enums.Role;
import com.quitmate.user.users.entity.enums.SettingStatus;
import com.quitmate.user.users.entity.enums.Sex;
import com.quitmate.user.users.entity.enums.SnsType;
import com.quitmate.user.users.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static com.quitmate.challenge.ChallengeFixture.deleteAll;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * KAN-274: 리워드를 걷어낸 뒤에도, 관리자 웹이 아직 옛 판일 때 보내는 요청(챌린지·미션에 reward 칸 포함)이
 * 실패하지 않아야 한다. 이 테스트는 옛 요청 모양을 그대로 재현해야 해서 reward 라는 글자가 남아 있다.
 */
@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class ChallengeLegacyRewardRequestApiTest {

    private static final String BASE = "/api/v1/admin/challenge";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtTokenGenerator jwtTokenGenerator;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        User admin = userRepository.save(User.builder()
                .email("admin@test.com")
                .password("encoded")
                .nickName("관리자")
                .phoneNumber("010-0000-0000")
                .sex(Sex.MALE)
                .role(Role.ADMIN)
                .snsType(SnsType.NORMAL)
                .settingStatus(SettingStatus.COMPLETE)
                .build());
        token = "Bearer " + jwtTokenGenerator.generate(LoginUserInfo.of(admin.getId())).getAccessToken();
    }

    @AfterEach
    void tearDown() {
        deleteAll(jdbcTemplate);
        userRepository.deleteAllInBatch();
    }

    @DisplayName("옛 관리자 웹 요청(챌린지·미션에 reward 포함)으로 등록·수정해도 성공하고, 응답에는 reward 가 없다")
    @Test
    void legacyRequestWithRewardStillWorks() throws Exception {
        String createBody = """
                {"title":"옛 요청","badge":"badge/old","content":"설명","reward":40,
                 "missions":[{"category":"HOLD","title":"참기","reward":10,"content":"참기"}]}""";

        String response = mockMvc.perform(post(BASE).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reward").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long challengeId = objectMapper.readTree(response).path("data").path("challengeId").asLong();
        long missionId = jdbcTemplate.queryForObject(
                "select id from mission where challenge_id = ? and use_yn = 'Y'", Long.class, challengeId);

        String updateBody = """
                {"title":"옛 수정","badge":"badge/old","content":"설명","reward":50,
                 "missions":[{"missionId":%d,"category":"HOLD","title":"참기","reward":20,"content":"참기"}]}"""
                .formatted(missionId);
        mockMvc.perform(put(BASE + "/{id}", challengeId).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(updateBody))
                .andExpect(status().isNoContent());

        mockMvc.perform(get(BASE + "/{id}", challengeId).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("옛 수정"))
                .andExpect(jsonPath("$.data.reward").doesNotExist())
                .andExpect(jsonPath("$.data.missions[0].reward").doesNotExist());
    }

    @DisplayName("옛 관리자 웹이 category=REWARD 로 검색해도 500 이 아니라 200 (파라미터가 바인딩되지 않아 무시된다)")
    @Test
    void legacyRewardSearchIsIgnored() throws Exception {
        mockMvc.perform(get(BASE).header("Authorization", token)
                        .param("category", "REWARD").param("keyword", "10"))
                .andExpect(status().isOk());
    }
}
