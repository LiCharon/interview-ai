package com.interviewai.service.impl;

import cn.hutool.json.JSONObject;
import com.interviewai.entity.InterviewQuestion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 追问链完整存储单元测试
 * <p>
 * 验证：第 2 层追问不再覆盖第 1 层（旧列保持第 1 层，链上追加第 2 层）；
 * 追问层数计算正确（原死分支修复）；resume/评分能识别当前在等哪一层回答。
 */
@DisplayName("追问链完整存储")
class AgentFollowUpChainTest {

    private InterviewQuestion q() {
        InterviewQuestion q = new InterviewQuestion();
        q.setId(1L);
        return q;
    }

    @Test
    @DisplayName("无追问：层数为 0，无等待中的追问")
    void noFollowUp() {
        InterviewQuestion q = q();
        assertEquals(0, AgentInterviewServiceImpl.countFollowUpDepth(q));
        assertNull(AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q));
    }

    @Test
    @DisplayName("第 1 层追问已出未答：层数为 1，等待中的是第 1 层")
    void firstLevelPending() {
        InterviewQuestion q = q();
        q.setFollowUpQuestion("追问1");
        // 出第 1 层时链已写入 [{"question":"追问1"}]
        AgentInterviewServiceImpl.saveFollowUps(q,
                List.of(new JSONObject().set("question", "追问1")));
        assertEquals(1, AgentInterviewServiceImpl.countFollowUpDepth(q));
        assertEquals("追问1", AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q));
    }

    @Test
    @DisplayName("第 1 层已答未评：层数为 1，等待主回答级（无待答追问）")
    void firstLevelAnswered() {
        InterviewQuestion q = q();
        q.setFollowUpQuestion("追问1");
        q.setFollowUpAnswer("回答1");
        JSONObject fu = new JSONObject().set("question", "追问1").set("answer", "回答1");
        AgentInterviewServiceImpl.saveFollowUps(q, List.of(fu));
        assertEquals(1, AgentInterviewServiceImpl.countFollowUpDepth(q));
        assertNull(AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q));
    }

    @Test
    @DisplayName("第 2 层追问已出未答：链完整保留第 1 层，层数为 2，等待第 2 层")
    void secondLevelPendingKeepsFirstLevel() {
        InterviewQuestion q = q();
        q.setFollowUpQuestion("追问1"); // 旧列保持第 1 层，不被覆盖
        q.setFollowUpAnswer("回答1");
        JSONObject fu1 = new JSONObject()
                .set("question", "追问1").set("answer", "回答1").set("score", 75);
        JSONObject fu2 = new JSONObject().set("question", "追问2");
        AgentInterviewServiceImpl.saveFollowUps(q, List.of(fu1, fu2));

        assertEquals(2, AgentInterviewServiceImpl.countFollowUpDepth(q));
        assertEquals("追问1", q.getFollowUpQuestion(),
                "旧列必须保持第 1 层，不能被第 2 层覆盖");
        assertEquals("追问2", AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q));
    }

    @Test
    @DisplayName("第 2 层已答：层数为 2，无等待中的追问")
    void secondLevelAnswered() {
        InterviewQuestion q = q();
        q.setFollowUpQuestion("追问1");
        q.setFollowUpAnswer("回答1");
        JSONObject fu1 = new JSONObject()
                .set("question", "追问1").set("answer", "回答1").set("score", 75);
        JSONObject fu2 = new JSONObject()
                .set("question", "追问2").set("answer", "回答2").set("score", 80);
        AgentInterviewServiceImpl.saveFollowUps(q, List.of(fu1, fu2));

        assertEquals(2, AgentInterviewServiceImpl.countFollowUpDepth(q));
        assertNull(AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q));
    }

    @Test
    @DisplayName("老数据兼容：第 1 层只存旧列、链为空 → 已答时无待答追问")
    void legacyDataFirstLevelInColumnOnly() {
        InterviewQuestion q = q();
        q.setFollowUpQuestion("追问1");
        q.setFollowUpAnswer("回答1");
        assertEquals(1, AgentInterviewServiceImpl.countFollowUpDepth(q));
        assertNull(AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q));
    }

    @Test
    @DisplayName("老数据兼容：第 1 层旧列未答、链为空 → 等待第 1 层")
    void legacyDataFirstLevelPending() {
        InterviewQuestion q = q();
        q.setFollowUpQuestion("追问1");
        assertEquals(1, AgentInterviewServiceImpl.countFollowUpDepth(q));
        assertEquals("追问1", AgentInterviewServiceImpl.getCurrentFollowUpQuestion(q));
    }

    @Test
    @DisplayName("链数据损坏：解析失败返回空列表，不抛异常")
    void corruptChainDataReturnsEmpty() {
        InterviewQuestion q = q();
        q.setFollowUps("{{{ 不是JSON");
        assertTrue(AgentInterviewServiceImpl.loadFollowUps(q).isEmpty());
    }

    @Test
    @DisplayName("saveFollowUps 序列化后能完整还原")
    void saveAndLoadRoundTrip() {
        InterviewQuestion q = q();
        JSONObject fu = new JSONObject()
                .set("question", "追问").set("answer", "回答").set("score", 88);
        AgentInterviewServiceImpl.saveFollowUps(q, List.of(fu));

        List<JSONObject> loaded = AgentInterviewServiceImpl.loadFollowUps(q);
        assertEquals(1, loaded.size());
        assertEquals("追问", loaded.get(0).getStr("question"));
        assertEquals(88, loaded.get(0).getInt("score"));
    }
}
