package com.classgap.bupt

import com.classgap.bupt.data.CloudAssignmentRules
import com.classgap.bupt.data.CloudHtml
import com.classgap.bupt.data.UCloudClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UCloudModelsTest {

    @Test
    fun submissionRulesMatchTeachingCloudFrontend() {
        assertTrue(CloudAssignmentRules.canSubmit(status = 2, assignmentStatus = 99, isOvertimeCommit = 0))
        assertTrue(CloudAssignmentRules.canSubmit(status = 2, assignmentStatus = 2, isOvertimeCommit = 0))
        assertFalse(CloudAssignmentRules.canSubmit(status = 2, assignmentStatus = 0, isOvertimeCommit = 0))
        assertFalse(CloudAssignmentRules.canSubmit(status = 2, assignmentStatus = 1, isOvertimeCommit = 0))
        assertFalse(CloudAssignmentRules.canSubmit(status = 1, assignmentStatus = 99, isOvertimeCommit = 0))
        assertTrue(CloudAssignmentRules.canSubmit(status = 3, assignmentStatus = 99, isOvertimeCommit = 0))
        assertFalse(CloudAssignmentRules.canSubmit(status = 3, assignmentStatus = 99, isOvertimeCommit = 1))
        assertFalse(CloudAssignmentRules.canSubmit(status = 3, assignmentStatus = 0, isOvertimeCommit = 0))
        assertTrue(CloudAssignmentRules.unavailableReason(2, 1, 0).contains("已批改"))
        assertTrue(CloudAssignmentRules.unavailableReason(1, 99, 0).contains("尚未开始"))
    }

    @Test
    fun convertsAssignmentHtmlToPlainText() {
        val html = "<p>请大家自由发挥，制作一个概率论课程相关的教案，</p><p>同时提交一个不少于5分钟的讲解视频。</p><ol><li>第一点</li><li>第二点</li></ol>"
        val text = CloudHtml.toPlainText(html)
        assertTrue(text.contains("请大家自由发挥"))
        assertTrue(text.contains("讲解视频"))
        assertTrue(text.contains("第一点"))
        assertTrue(text.contains("第二点"))
        assertFalse(text.contains("<p>"))
    }

    @Test
    fun parsesAndRoundTripsCloudCookies() {
        val raw = "iClass-token=eyJhbGci.payload.sig; iClass-identity=JS005%3Aundefined; iClass-current-term=2026-2027-1; other=ignore"
        val parsed = UCloudClient.parseCookieString(raw)
        assertEquals("eyJhbGci.payload.sig", parsed[UCloudClient.TOKEN_KEY])
        assertEquals("JS005:undefined", parsed["iClass-identity"])
        assertEquals("2026-2027-1", parsed["iClass-current-term"])

        val encoded = UCloudClient.serializeCookies(parsed)
        val restored = UCloudClient.deserializeCookies(encoded)
        assertEquals("eyJhbGci.payload.sig", restored[UCloudClient.TOKEN_KEY])
        assertEquals("JS005:undefined", restored["iClass-identity"])
        assertEquals("2026-2027-1", restored["iClass-current-term"])
        assertFalse(restored.containsKey("other"))

        assertTrue(UCloudClient.parseCookieString(null).isEmpty())
        assertTrue(UCloudClient.deserializeCookies("not-json").isEmpty())
    }
}