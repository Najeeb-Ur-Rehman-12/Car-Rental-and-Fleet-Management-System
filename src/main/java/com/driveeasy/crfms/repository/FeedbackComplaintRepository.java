package com.driveeasy.crfms.repository;
import com.driveeasy.crfms.model.FeedbackComplaint;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface FeedbackComplaintRepository extends JpaRepository<FeedbackComplaint, Long> {
    List<FeedbackComplaint> findAllByOrderByIdDesc();
    List<FeedbackComplaint> findByCustomerIdOrderByIdDesc(Long customerId);
}
