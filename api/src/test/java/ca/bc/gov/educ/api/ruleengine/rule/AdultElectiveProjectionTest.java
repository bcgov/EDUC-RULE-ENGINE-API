package ca.bc.gov.educ.api.ruleengine.rule;

import ca.bc.gov.educ.api.ruleengine.dto.RuleProcessorData;
import ca.bc.gov.educ.api.ruleengine.dto.StudentCourse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AdultElectiveProjectionTest {
    @Test
    void projectsWorkExperienceAlongsideActiveLivingAndArtStudio() throws IOException {
        assertAdultProjection("VAST", "WEX", "12A");
    }

    @Test
    void projectsArtStudioAlongsideActiveLivingAndWorldHistory() throws IOException {
        assertAdultProjection("WH", "VAST", "12");
    }

    private void assertAdultProjection(String second, String third, String level) throws IOException {
        RuleProcessorData data = scenario(second, third, level);
        selectElectives(data);
        new MinAdultCoursesRule(data).fire();

        assertEquals(5, data.getStudentCourses().stream().filter(StudentCourse::isUsed).count());
        for (StudentCourse course : data.getStudentCourses()) {
            assertEquals(!"CUL".equals(course.getCourseCode()), course.isUsed(), course.getCourseCode());
            if (course.isProjected()) {
                assertEquals(4, course.getCreditsUsedForGrad(), course.getCourseCode());
            }
        }
        assertTrue(data.getNonGradReasons() == null || data.getNonGradReasons().isEmpty());
    }

    @Test
    void twoPostStartCoursesStillFailTheAdultMinimum() throws IOException {
        RuleProcessorData data = scenario("VAST", "WEX", "12A");
        data.getStudentCourses().removeIf(course -> "WEX".equals(course.getCourseCode()));
        selectElectives(data);
        new MinAdultCoursesRule(data).fire();

        assertTrue(data.getNonGradReasons().stream().anyMatch(reason -> "504".equals(reason.getRule())));
    }

    @Test
    void otherProgramsStillPreferCompletedElectivesEvenWithAnAdultStartDate() throws IOException {
        RuleProcessorData data = scenario("VAST", "WEX", "12A");
        data.getGradProgram().setProgramCode("2023-EN");
        new MinCreditsElective12Rule(data).fire();
        assertTrue(data.getStudentCourses().stream()
                .anyMatch(course -> "CUL".equals(course.getCourseCode()) && course.isUsed()));

        RuleProcessorData other = scenario("VAST", "WEX", "12A");
        other.getGradProgram().setProgramCode("2023-EN");
        new MinCreditsElective12OtherRule(other).fire();
        assertTrue(other.getStudentCourses().stream()
                .anyMatch(course -> "CUL".equals(course.getCourseCode()) && course.isUsed()));
    }

    private void selectElectives(RuleProcessorData data) {
        new MinCreditsElective12Rule(data).fire();
        new MinCreditsElective12OtherRule(data).fire();
    }

    private RuleProcessorData scenario(String second, String third, String level) throws IOException {
        RuleProcessorData data = new ObjectMapper().readValue(
                getClass().getResource("/1950-EN.json"), RuleProcessorData.class);
        data.setProjected(true);
        data.getGradStatus().setAdultStartDate(LocalDate.of(2025, 3, 18));
        data.setExcludedCourses(new ArrayList<>());
        // Language Arts and Mathematics already occupy both carry-forward slots.
        StudentCourse math = course("WPM", "11", "2024/06", false);
        StudentCourse english = course("ENFP", "12", "2025/01", false);
        math.setUsed(true);
        english.setUsed(true);
        StudentCourse culinary = course("CUL", "12A", "2025/01", false);
        culinary.setCompletedCourseLetterGrade("A");
        culinary.setCompletedCoursePercentage(95.0);
        data.setStudentCourses(new ArrayList<>(List.of(math, english, culinary,
                course("ACLV", "12", "2027/01", true),
                course(second, "12", "2027/01", true),
                course(third, level, "2027/01", true))));
        new MatchCreditsRule(data).splitSortStudentCourses(data.getStudentCourses(),
                data.getGradStatus().getAdultStartDate());
        return data;
    }

    private StudentCourse course(String code, String level, String session, boolean projected) {
        StudentCourse course = new StudentCourse();
        course.setCourseCode(code);
        course.setCourseLevel(level);
        course.setSessionDate(session);
        course.setProjected(projected);
        course.setCredits(4);
        course.setGradReqMet("");
        course.setGradReqMetDetail("");
        return course;
    }
}
