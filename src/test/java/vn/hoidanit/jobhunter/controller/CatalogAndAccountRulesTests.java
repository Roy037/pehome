package vn.hoidanit.jobhunter.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import jakarta.validation.Validation;
import vn.hoidanit.jobhunter.domain.Company;
import vn.hoidanit.jobhunter.domain.Job;
import vn.hoidanit.jobhunter.domain.Role;
import vn.hoidanit.jobhunter.domain.Skill;
import vn.hoidanit.jobhunter.domain.User;
import vn.hoidanit.jobhunter.repository.PermissionRepository;
import vn.hoidanit.jobhunter.repository.RoleRepository;
import vn.hoidanit.jobhunter.repository.SkillRepository;
import vn.hoidanit.jobhunter.service.RoleService;
import vn.hoidanit.jobhunter.service.SkillService;
import vn.hoidanit.jobhunter.service.UserService;
import vn.hoidanit.jobhunter.util.error.ConflictException;

class CatalogAndAccountRulesTests {
    SkillRepository skills = mock(SkillRepository.class);
    RoleRepository roles = mock(RoleRepository.class);
    UserService users = mock(UserService.class);
    SkillController skillController = new SkillController(new SkillService(skills), users);
    RoleController roleController = new RoleController(new RoleService(roles, mock(PermissionRepository.class)));

    static Skill skill(long id, String name) {
        Skill skill = new Skill();
        skill.setId(id);
        skill.setName(name);
        skill.setCreatedBy("admin@example.com");
        skill.setUpdatedBy("admin@example.com");
        return skill;
    }

    static Role role(long id, String name) {
        Role role = new Role();
        role.setId(id);
        role.setName(name);
        return role;
    }

    @Test
    void aSkillKeepsItsOwnNameWhenOnlyTheAccentsChange() throws Exception {
        when(skills.findById(5L)).thenReturn(Optional.of(skill(5, "Ke toan")));
        when(skills.existsByName("Kế toán")).thenReturn(true); // the column ignores accents, so it finds the skill itself
        when(skills.save(any(Skill.class))).thenAnswer(call -> call.getArgument(0));
        assertEquals("Kế toán", skillController.update(skill(5, "Kế toán")).getBody().getName());

        when(skills.existsByNameAndIdNot("Java", 5)).thenReturn(true);
        assertThrows(ConflictException.class, () -> skillController.update(skill(5, "Java")));
    }

    @Test
    void aRoleCannotTakeTheNameOfAnotherRole() throws Exception {
        when(roles.findById(9L)).thenReturn(Optional.of(role(9, "Thử")));
        when(roles.save(any(Role.class))).thenAnswer(call -> call.getArgument(0));
        when(roles.existsByNameAndIdNot("HR", 9)).thenReturn(true);

        assertThrows(ConflictException.class, () -> roleController.update(role(9, "HR")));
        assertEquals("Thử", roleController.update(role(9, "Thử")).getBody().getName());
    }

    @Test
    void shortPasswordsAreRefusedForSignUpAndForAccountsMadeByAnAdmin() {
        User user = new User();
        user.setEmail("an@example.com");
        user.setPassword("abc");
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            assertFalse(factory.getValidator().validateProperty(user, "password").isEmpty());
            user.setPassword("abcdef");
            assertTrue(factory.getValidator().validateProperty(user, "password").isEmpty());
        }
    }

    @Test
    void publicAnswersNeverCarryTheSignInEmailOfTheAuthor() throws Exception {
        Company company = new Company();
        company.setCreatedBy("admin@example.com");
        company.setUpdatedBy("admin@example.com");
        Job job = new Job();
        job.setCreatedBy("hr@example.com");
        job.setUpdatedBy("hr@example.com");
        job.setCompany(company);
        job.setSkills(List.of(skill(1, "Java")));

        String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(job);

        assertFalse(json.contains("@example.com"), json);
    }

    @Test
    void onlyAnAdminSeesWhoEditedASkill() {
        Pageable page = PageRequest.of(0, 10);
        when(skills.findAll(any(Specification.class), any(Pageable.class))).thenReturn(new PageImpl<>(List.of(skill(1, "Java")), page, 1));
        Specification<Skill> all = (root, query, cb) -> null;

        Skill seenByGuest = (Skill) ((List<?>) skillController.getAll(all, page).getBody().getResult()).get(0);
        assertNull(seenByGuest.getCreatedBy());
        assertEquals("Java", seenByGuest.getName());

        User admin = new User();
        admin.setRole(role(1, "SUPER_ADMIN"));
        when(users.currentUserOrNull()).thenReturn(admin);
        Skill seenByAdmin = (Skill) ((List<?>) skillController.getAll(all, page).getBody().getResult()).get(0);
        assertEquals("admin@example.com", seenByAdmin.getCreatedBy());
    }
}
