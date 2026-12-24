package vn.hoidanit.jobhunter.config;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import vn.hoidanit.jobhunter.util.error.IdInvalidException;

class FilterGuardInterceptorTests {
    private final FilterGuardInterceptor guard = new FilterGuardInterceptor();

    private boolean allows(String param, String value) throws Exception {
        return allowsOn(null, param, value);
    }

    private boolean allowsOn(String path, String param, String value) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE, path);
        request.addParameter(param, value);
        return guard.preHandle(request, new MockHttpServletResponse(), new Object());
    }

    @Test
    void refusesExpressionsThatReachSecrets() {
        assertThrows(IdInvalidException.class, () -> allows("filter", "password ~ 'a'"));
        assertThrows(IdInvalidException.class, () -> allows("filter", "company.users.refreshToken ~ 'eyJ'"));
        assertThrows(IdInvalidException.class, () -> allows("filter", "user.tokenHash : 'x'"));
        assertThrows(IdInvalidException.class, () -> allows("filter", "PASSWORD ~ 'a'"), "case-insensitive");
        assertThrows(IdInvalidException.class, () -> allows("sort", "user.password,asc"));
        assertThrows(IdInvalidException.class, () -> allows("filter", "name ~ 'x' and users.id > 0"));
    }

    @Test
    void allowsOrdinaryFiltersAndWordsInsideStringLiterals() throws Exception {
        assertTrue(allows("filter", "active : true and salary > 1000"));
        assertTrue(allows("filter", "name ~ 'password manager developer'"), "searching for the word is fine");
        assertTrue(allows("filter", "name ~ 'it\\'s a password' and locked : false"), "escaped quote inside a literal");
        assertTrue(allows("sort", "createdAt,desc"));
        assertTrue(allows("page", "1"), "other parameters are not inspected");
    }

    @Test
    void publicListsOnlyAcceptTheirOwnFields() {
        for (String filter : new String[] { "resumes.email : 'an@example.com'", "createdBy ~ 'hr'", "company.createdBy ~ 'a'",
                "skills.subscribers.email ~ 'an'", "size(resumes) > 3" }) {
            assertThrows(IdInvalidException.class, () -> allowsOn("/api/v1/jobs", "filter", filter), filter);
        }
        assertThrows(IdInvalidException.class, () -> allowsOn("/api/v1/jobs", "sort", "resumes.email,asc"));
        assertThrows(IdInvalidException.class, () -> allowsOn("/api/v1/companies", "filter", "phone ~ '09'"));
        assertThrows(IdInvalidException.class, () -> allowsOn("/api/v1/companies", "filter", "jobs.resumes.email : 'a'"));
        assertThrows(IdInvalidException.class, () -> allowsOn("/api/v1/skills", "filter", "subscribers.email ~ 'an'"));
        assertThrows(IdInvalidException.class, () -> allows("filter", "user.resumes.job.id : 5"), "nor through a signed-in list");
    }

    @Test
    void publicListsKeepEveryFilterTheWebsiteSends() throws Exception {
        for (String filter : new String[] {
                "active : true and locked : false and (endDate is null or endDate > '2026-12-24T00:00:00Z') and (startDate is null or startDate <= '2026-12-24T00:00:00Z')",
                "name ~~ '*java*' and location in ['HANOI'] and skills.id in [1, 2] and level in ['JUNIOR'] and employmentType in ['FULL_TIME'] and workMode in ['REMOTE'] and company.companyType in ['PRODUCT']",
                "company.approved : true and (salary > 0 or salaryMax > 0) and createdAt > '2026-12-17'",
                "id > 0 and company.id : 26 and not (salary ~ '10')" }) {
            assertTrue(allowsOn("/api/v1/jobs", "filter", filter), filter);
        }
        for (String sort : new String[] { "pinnedUntil,desc", "createdAt,desc", "salary,asc", "updatedAt,desc", "name,asc" }) {
            assertTrue(allowsOn("/api/v1/jobs", "sort", sort), sort);
        }
        assertTrue(allowsOn("/api/v1/companies", "filter", "approved : false and rejectionReason is null"));
        assertTrue(allowsOn("/api/v1/companies", "filter", "name ~~ '*fpt*' and address ~ 'Hà Nội'"));
        assertTrue(allowsOn("/api/v1/skills", "filter", "name ~ 'Java'"));
        assertTrue(allowsOn("/api/v1/orders", "filter", "user.email ~~ '*an*' and txnRef ~~ '*1*'"), "admin lists stay free-form");
    }
}
