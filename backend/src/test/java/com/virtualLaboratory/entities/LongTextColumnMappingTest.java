package com.virtualLaboratory.entities;

import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest
@Transactional
class LongTextColumnMappingTest {

    @Autowired
    private AssignmentRepository assignmentRepository;

    @Autowired
    private SubmissionRepository submissionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void persistsAndReadsLongTextAcrossAllFiveColumnsInH2MySqlMode() {
        String longDescription = ("Problem statement with UTF-8 symbols ≤ → ∑.\n").repeat(200);
        String longStarterCode = ("public class Solution {\n    // starter line\n}\n").repeat(180);
        String longSubmissionCode = ("System.out.println(\"line\");\n").repeat(250);
        String longStdout = ("output line 1234567890\n").repeat(300);
        String longStderr = ("warning: diagnostic trace\n").repeat(250);

        Assignment assignment = new Assignment();
        assignment.setTitle("Long Coding Problem");
        assignment.setDescription(longDescription);
        assignment.setStarterCode(longStarterCode);
        Assignment savedAssignment = assignmentRepository.saveAndFlush(assignment);

        Submission submission = new Submission();
        submission.setAssignment(savedAssignment);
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
