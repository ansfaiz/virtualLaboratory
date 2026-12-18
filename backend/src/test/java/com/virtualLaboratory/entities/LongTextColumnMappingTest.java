package com.virtualLaboratory.entities;

import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Transactional
class LongTextColumnMappingTest {

    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private ProgrammingLanguageRepository languageRepository;
    @Autowired private AssignmentRepository assignmentRepository;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private EntityManager entityManager;

    @Test
    void persistsAndReadsLongTextAcrossAllFiveColumnsInH2MySqlMode() {
        User ga = new User();
        ga.setFullName("GA");
        ga.setEmail("ga.lt@test.com");
        ga.setPassword("hash");
        ga.setRole(User.Role.GLOBAL_ADMIN);
        ga.setAccountStatus(User.AccountStatus.ACTIVE);
        ga = userRepository.save(ga);

        College college = new College();
        college.setName("LT College");
        college.setCode("LT-1");
        college.setOfficialEmail("lt@college.edu");
        college.setStatus(College.Status.ACTIVE);
        college.setApprovedBy(ga);
        college.setApprovedAt(Instant.now());
        college = collegeRepository.save(college);

        Department department = new Department();
        department.setCollege(college);
        department.setName("LT CS");
        department.setCode("LT-CS");
        department.setActive(true);
        department = departmentRepository.save(department);

        User teacherUser = new User();
        teacherUser.setCollege(college);
        teacherUser.setFullName("Teacher LT");
        teacherUser.setEmail("teacher.lt@test.com");
        teacherUser.setPassword("hash");
        teacherUser.setRole(User.Role.TEACHER);
        teacherUser.setAccountStatus(User.AccountStatus.ACTIVE);
        teacherUser = userRepository.save(teacherUser);

        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        teacher.setCollege(college);
        teacher.setDepartment(department);
        teacher.setEmployeeId("EMP-LT-1");
        teacher = teacherRepository.save(teacher);

        User studentUser = new User();
        studentUser.setCollege(college);
        studentUser.setFullName("Student LT");
        studentUser.setEmail("student.lt@test.com");
        studentUser.setPassword("hash");
        studentUser.setRole(User.Role.STUDENT);
        studentUser.setAccountStatus(User.AccountStatus.ACTIVE);
        studentUser = userRepository.save(studentUser);

        Student student = new Student();
        student.setUser(studentUser);
        student.setCollege(college);
        student.setDepartment(department);
        student.setRollNumber("ROLL-LT-1");
        student = studentRepository.save(student);

        ProgrammingLanguage language = new ProgrammingLanguage();
        language.setName("Java-LT");
        language.setVersion("21");
        language.setExtension(".java");
        language.setActive(true);
        language = languageRepository.save(language);

        String longDescription = ("Problem statement with UTF-8 symbols ≤ → ∑.\n").repeat(200);
        String longStarterCode = ("public class Solution {\n    // starter line\n}\n").repeat(180);
        String longSubmissionCode = ("System.out.println(\"line\");\n").repeat(250);
        String longStdout = ("output line 1234567890\n").repeat(300);
        String longStderr = ("warning: diagnostic trace\n").repeat(250);

        Assignment assignment = new Assignment();
        assignment.setCollege(college);
        assignment.setTeacher(teacher);
        assignment.setLanguage(language);
        assignment.setTitle("Long Coding Problem");
        assignment.setDescription(longDescription);
        assignment.setStarterCode(longStarterCode);
        Assignment savedAssignment = assignmentRepository.saveAndFlush(assignment);

        Submission submission = new Submission();
        submission.setCollege(college);
        submission.setAssignment(savedAssignment);
        submission.setStudent(student);
        submission.setCode(longSubmissionCode);
        submission.setStdout(longStdout);
        submission.setStderr(longStderr);
        Submission savedSubmission = submissionRepository.saveAndFlush(submission);

        entityManager.clear();

        Assignment reloadedAssignment = assignmentRepository.findById(savedAssignment.getId()).orElse(null);
        assertNotNull(reloadedAssignment);
        assertEquals(longDescription, reloadedAssignment.getDescription());
        assertEquals(longStarterCode, reloadedAssignment.getStarterCode());

        Submission reloadedSubmission = submissionRepository.findById(savedSubmission.getId()).orElse(null);
        assertNotNull(reloadedSubmission);
        assertEquals(longSubmissionCode, reloadedSubmission.getCode());
        assertEquals(longStdout, reloadedSubmission.getStdout());
        assertEquals(longStderr, reloadedSubmission.getStderr());
    }
}
