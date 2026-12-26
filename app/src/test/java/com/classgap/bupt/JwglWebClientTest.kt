package com.classgap.bupt

import com.classgap.bupt.data.JwglWebClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JwglWebClientTest {

    @Test
    fun parsesClassroomMetaFromRealSelectIds() {
        val html = """
            <html><body>
            <select name="xnxqh" id="xnxqh" class="form-control">
              <option value="2025-2026-2">2025-2026-2</option>
              <option value="2026-2027-1" selected="selected">2026-2027-1</option>
            </select>
            <select id="kbjcmsid">
              <option value="9475847A3F3033D1E05377B5030AA94D" selected>节次模式</option>
            </select>
            </body></html>
        """.trimIndent()
        val client = JwglWebClient()
        val meta = client.parseClassroomMeta(html)
        assertEquals("2026-2027-1", meta.semester)
        assertEquals("9475847A3F3033D1E05377B5030AA94D", meta.timeModeId)
    }

    @Test
    fun parsesGradeTableAndComputesWeightedSummary() {
        val html = """
            <html><body>
            <div>所修门数:3&nbsp;&nbsp;所修总学分:6.5</div>
            <table id="dataList">
              <tr>
                <th>序号</th><th>开课学期</th><th>课程编号</th><th>课程名称</th><th>分组名</th>
                <th>成绩</th><th>成绩标识</th><th>学分</th><th>总学时</th><th>绩点</th>
                <th>补重学期</th><th>考核方式</th><th>课程属性</th><th>课程性质</th><th>通选课类别</th>
              </tr>
              <tr>
                <td>1</td><td>2025-2026-1</td><td>A001</td><td>高等数学</td><td></td>
                <td>90</td><td></td><td>4</td><td>64</td><td>3.9</td>
                <td></td><td>考试</td><td>必修</td><td>公共课</td><td></td>
              </tr>
              <tr>
                <td>2</td><td>2025-2026-2</td><td>A002</td><td>大学物理</td><td></td>
                <td>70</td><td></td><td>2.5</td><td>40</td><td>3.0</td>
                <td></td><td>考试</td><td>必修</td><td>公共课</td><td></td>
              </tr>
              <tr>
                <td>3</td><td>2025-2026-2</td><td>A003</td><td>体育</td><td></td>
                <td>及格</td><td></td><td>0</td><td>32</td><td>0</td>
                <td></td><td>考查</td><td>必修</td><td>公共课</td><td></td>
              </tr>
            </table>
            </body></html>
        """.trimIndent()
        val client = JwglWebClient()
        val grades = client.parseGrades(html, 123L)
        assertEquals(3, grades.entries.size)
        assertEquals(3, grades.totalCourses)
        assertEquals(6.5, grades.totalCredits, 0.0001)
        assertEquals(listOf("2025-2026-2", "2025-2026-1"), grades.terms)
        assertEquals(123L, grades.fetchedAt)

        val math = grades.entries.first()
        assertEquals("高等数学", math.courseName)
        assertEquals("90", math.score)
        assertEquals(4.0, math.credit!!, 0.0001)
        assertEquals(3.9, math.gpa!!, 0.0001)
        assertEquals("考试", math.examType)
        assertEquals("必修", math.attribute)
        assertEquals("公共课", math.nature)
        assertFalse(math.isFailed)

        val pe = grades.entries.last()
        assertTrue(pe.scoreValue == null)
        assertFalse(pe.isFailed)

        // (3.9*4 + 3.0*2.5) / 6.5
        assertEquals((3.9 * 4 + 3.0 * 2.5) / 6.5, grades.weightedGpa!!, 0.0001)
        // (90*4 + 70*2.5) / 6.5；体育无数字成绩不计入加权平均
        assertEquals((90 * 4 + 70 * 2.5) / 6.5, grades.weightedAverage!!, 0.0001)
    }

    @Test
    fun marksFailedScores() {
        val html = """
            <table id="dataList">
              <tr><td>1</td><td>2025-2026-1</td><td>B1</td><td>课程A</td><td></td><td>55</td><td></td><td>2</td><td>32</td><td>1.0</td><td></td><td>考试</td><td>必修</td><td>公共课</td><td></td></tr>
              <tr><td>2</td><td>2025-2026-1</td><td>B2</td><td>课程B</td><td></td><td>不及格</td><td></td><td>1</td><td>16</td><td>0</td><td></td><td>考查</td><td>必修</td><td>公共课</td><td></td></tr>
            </table>
        """.trimIndent()
        val grades = JwglWebClient().parseGrades(html, 1L)
        assertTrue(grades.entries[0].isFailed)
        assertTrue(grades.entries[1].isFailed)
        assertNotNull(grades.weightedAverage)
    }
}