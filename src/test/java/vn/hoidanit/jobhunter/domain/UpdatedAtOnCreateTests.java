package vn.hoidanit.jobhunter.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.PropertyAccessorFactory;
import org.springframework.test.util.ReflectionTestUtils;

class UpdatedAtOnCreateTests {

    // the admin lists sort by updatedAt: a new row without one would land on the last page
    @ParameterizedTest
    @ValueSource(classes = { Company.class, Job.class, Permission.class, Resume.class, Role.class, Skill.class,
            Subscriber.class, User.class })
    void aNewRowIsAlsoTheMostRecentlyUpdatedOne(Class<?> type) throws Exception {
        Object row = type.getDeclaredConstructor().newInstance();
        ReflectionTestUtils.invokeMethod(row, "handleBeforeCreate");
        var bean = PropertyAccessorFactory.forBeanPropertyAccess(row);
        assertThat(bean.getPropertyValue("updatedAt")).isNotNull().isEqualTo(bean.getPropertyValue("createdAt"));
    }
}
