package vn.hoidanit.jobhunter.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import vn.hoidanit.jobhunter.domain.Job;
import vn.hoidanit.jobhunter.repository.CompanyRepository;
import vn.hoidanit.jobhunter.repository.JobRepository;
import vn.hoidanit.jobhunter.repository.ResumeRepository;
import vn.hoidanit.jobhunter.repository.SkillRepository;

class JobUpdateTests {
    @Test
    void anEditedDescriptionIsSaved() throws Exception {
        JobRepository jobRepository = mock(JobRepository.class);
        JobService service = new JobService(jobRepository, mock(SkillRepository.class), mock(CompanyRepository.class),
                mock(UserService.class), mock(ResumeRepository.class), mock(NotificationService.class), mock(PlanService.class));
        when(jobRepository.save(any(Job.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Job inDB = new Job();
        inDB.setDescription("<p>Mô tả cũ</p>");
        Job body = new Job();
        body.setDescription("<p>Mô tả mới</p>");

        service.update(body, inDB);

        ArgumentCaptor<Job> saved = ArgumentCaptor.forClass(Job.class);
        verify(jobRepository).save(saved.capture());
        assertEquals("<p>Mô tả mới</p>", saved.getValue().getDescription());
    }
}
