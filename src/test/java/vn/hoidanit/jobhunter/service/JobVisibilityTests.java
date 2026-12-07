package vn.hoidanit.jobhunter.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import vn.hoidanit.jobhunter.domain.Company;
import vn.hoidanit.jobhunter.domain.Job;
import vn.hoidanit.jobhunter.domain.Role;
import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.repository.CompanyRepository;
import vn.hoidanit.jobhunter.repository.JobRepository;
import vn.hoidanit.jobhunter.repository.ResumeRepository;
import vn.hoidanit.jobhunter.repository.SkillRepository;

/** A post of a company that is still waiting for approval (or was rejected) must not be public. */
class JobVisibilityTests {
    private final UserService users = mock(UserService.class);
    private final JobRepository jobs = mock(JobRepository.class);
    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final JobService service = new JobService(this.jobs, mock(SkillRepository.class),
            mock(CompanyRepository.class), this.users, this.resumes, mock(NotificationService.class),
            mock(PlanService.class));

    private static Company company(long id, boolean approved) {
        Company company = new Company();
        company.setId(id);
        company.setApproved(approved);
        return company;
    }

    private static Job job(Company company, boolean locked) {
        Job job = new Job();
        job.setCompany(company);
        job.setLocked(locked);
        return job;
    }

    private static User employerOf(Company company) {
        User user = new User();
        user.setCompany(company);
        return user;
    }

    private static User admin() {
        User admin = new User();
        Role role = new Role();
        role.setName("SUPER_ADMIN");
        admin.setRole(role);
        return admin;
    }

    @Test
    void anApprovedCompanysOpenPostIsPublic() {
        assertTrue(this.service.isVisible(job(company(1, true), false)));
        assertTrue(this.service.isVisible(job(null, false)), "a post with no company stays as it was");
    }

    @Test
    void aPendingCompanysPostIsHiddenFromEveryoneExceptItsOwnEmployersAndAdmins() {
        Company pending = company(2, false);
        Job post = job(pending, false);

        when(this.users.currentUserOrNull()).thenReturn(null);
        assertFalse(this.service.isVisible(post), "anonymous visitor");

        when(this.users.currentUserOrNull()).thenReturn(employerOf(company(3, true)));
        assertFalse(this.service.isVisible(post), "an employer of another company");

        when(this.users.currentUserOrNull()).thenReturn(employerOf(pending));
        assertTrue(this.service.isVisible(post), "its own employer");

        when(this.users.currentUserOrNull()).thenReturn(admin());
        assertTrue(this.service.isVisible(post), "an admin");
    }

    @Test
    void aLockedPostOfAnApprovedCompanyIsStillHidden() {
        when(this.users.currentUserOrNull()).thenReturn(null);
        assertFalse(this.service.isVisible(job(company(1, true), true)));
    }

    @SuppressWarnings("unchecked")
    @Test
    void applicantCountsShowOnlyToAdminsAndThePostsOwnEmployer() {
        Company mine = company(1, true);
        Job own = job(mine, false);
        own.setId(10);
        Job other = job(company(2, true), false);
        other.setId(20);
        when(this.jobs.findAll(nullable(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(own, other)));
        when(this.resumes.countByJobIds(List.of(10L))).thenReturn(List.<Object[]>of(new Object[] { 10L, 3L }));
        when(this.resumes.countByJobIds(List.of(10L, 20L))).thenReturn(List.<Object[]>of(new Object[] { 10L, 3L }));

        when(this.users.currentUserOrNull()).thenReturn(null);
        this.service.fetchAll(null, PageRequest.of(0, 10));
        assertNull(own.getApplicants(), "anonymous visitor");

        when(this.users.currentUserOrNull()).thenReturn(employerOf(mine));
        this.service.fetchAll(null, PageRequest.of(0, 10));
        assertEquals(3L, own.getApplicants());
        assertNull(other.getApplicants(), "another company's post");

        when(this.users.currentUserOrNull()).thenReturn(admin());
        this.service.fetchAll(null, PageRequest.of(0, 10));
        assertEquals(0L, other.getApplicants(), "a post nobody applied to");
    }
}
