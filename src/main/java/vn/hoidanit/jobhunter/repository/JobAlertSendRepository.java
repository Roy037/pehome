package vn.hoidanit.jobhunter.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import vn.hoidanit.jobhunter.domain.JobAlertSend;

@Repository
public interface JobAlertSendRepository extends JpaRepository<JobAlertSend, Long> {
    List<JobAlertSend> findTop5BySubscriberIdOrderBySentAtDesc(long subscriberId);
}
