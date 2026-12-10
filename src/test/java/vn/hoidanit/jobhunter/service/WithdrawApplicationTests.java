package vn.hoidanit.jobhunter.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import vn.hoidanit.jobhunter.domain.Resume;
import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.repository.JobRepository;
import vn.hoidanit.jobhunter.repository.ResumeRepository;
import vn.hoidanit.jobhunter.repository.UserRepository;
import vn.hoidanit.jobhunter.util.constant.ResumeStateEnum;
import vn.hoidanit.jobhunter.util.error.ConflictException;
import vn.hoidanit.jobhunter.util.error.PermissionException;

class WithdrawApplicationTests {
    ResumeRepository resumes = mock(ResumeRepository.class);
    UserService users = mock(UserService.class);
    ResumeService service = new ResumeService(resumes, mock(UserRepository.class), mock(JobRepository.class), users,
            mock(EmailService.class), mock(FileService.class), mock(PlanService.class), mock(NotificationService.class));
    User applicant = new User();
    Resume resume = new Resume();

    @BeforeEach
    void setUp() throws Exception {
        applicant.setId(7);
        resume.setId(90);
        resume.setUser(applicant);
        resume.setStatus(ResumeStateEnum.REVIEWING);
        when(resumes.findById(90L)).thenReturn(Optional.of(resume));
        when(users.handleGetCurrentUser()).thenReturn(applicant);
    }

    @Test
    void theApplicantCanWithdrawAnOpenApplication() throws Exception {
        service.withdraw(90);

        verify(resumes).delete(resume);
    }

    @Test
    void someoneElsesApplicationIsRefused() throws Exception {
        User other = new User();
        other.setId(8);
        when(users.handleGetCurrentUser()).thenReturn(other);

        assertThrows(PermissionException.class, () -> service.withdraw(90));
        verify(resumes, never()).delete(resume);
    }

    @Test
    void aDecidedApplicationStaysOnRecord() {
        resume.setStatus(ResumeStateEnum.ACCEPTED);

        assertThrows(ConflictException.class, () -> service.withdraw(90));
        verify(resumes, never()).delete(resume);
    }
}
