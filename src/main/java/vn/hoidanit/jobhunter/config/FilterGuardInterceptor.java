package vn.hoidanit.jobhunter.config;

import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import vn.hoidanit.jobhunter.util.error.IdInvalidException;

/**
 * The list endpoints accept a free-form spring-filter expression and sort, which can walk entity relations
 * (e.g. {@code company.users.refreshToken ~ 'eyJ'}). Used as a yes/no question it would leak password hashes and live
 * refresh tokens one character at a time, so expressions that name those fields (or the company -> users relation)
 * are refused before they reach a controller. String literals are ignored, so searching for the word "password" in a
 * job title still works. The lists that anyone can read go further and accept only the fields named here.
 */
public class FilterGuardInterceptor implements HandlerInterceptor {

    private static final Pattern STRING_LITERAL = Pattern.compile("'(?:\\\\.|[^'\\\\])*'");
    private static final Pattern FORBIDDEN = Pattern
            .compile("(?i)\\b(password|refreshToken|tokenHash|users|resumes|subscribers)\\b");
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_]\\w*(?:\\.\\w+)*");
    private static final Set<String> KEYWORDS = Set.of("and", "or", "not", "in", "is", "null", "empty", "true", "false",
            "asc", "desc");
    private static final Map<String, Set<String>> PUBLIC_FIELDS = Map.of(
            "/api/v1/jobs", Set.of("id", "name", "location", "salary", "salaryMax", "level", "employmentType", "workMode",
                    "quantity", "active", "locked", "startDate", "endDate", "pinnedUntil", "createdAt", "updatedAt",
                    "company.id", "company.name", "company.companyType", "company.approved", "skills.id", "skills.name"),
            "/api/v1/companies", Set.of("id", "name", "address", "companyType", "approved", "rejectionReason", "createdAt",
                    "updatedAt"),
            "/api/v1/skills", Set.of("id", "name", "createdAt", "updatedAt"));

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Object path = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        Set<String> fields = path == null ? null : PUBLIC_FIELDS.get(path);
        for (String name : new String[] { "filter", "sort" }) {
            String[] values = request.getParameterValues(name);
            if (values == null) {
                continue;
            }
            for (String value : values) {
                String identifiersOnly = STRING_LITERAL.matcher(value).replaceAll("''");
                if (FORBIDDEN.matcher(identifiersOnly).find() || !usesOnly(fields, identifiersOnly)) {
                    throw new IdInvalidException("Bộ lọc không hợp lệ.");
                }
            }
        }
        return true;
    }

    private static boolean usesOnly(Set<String> fields, String expression) {
        if (fields == null) {
            return true;
        }
        Matcher identifiers = IDENTIFIER.matcher(expression);
        while (identifiers.find()) {
            if (!fields.contains(identifiers.group()) && !KEYWORDS.contains(identifiers.group().toLowerCase())) {
                return false;
            }
        }
        return true;
    }
}
