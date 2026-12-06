package com.driveeasy.crfms.service;

import com.driveeasy.crfms.domain.interfaces.Notifier;
import com.driveeasy.crfms.model.*;
import com.driveeasy.crfms.repository.*;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class FeedbackService {
    private final FeedbackComplaintRepository feedbackRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final Notifier notifier;

    public FeedbackService(FeedbackComplaintRepository feedbackRepository, UserRepository userRepository,
                           BookingRepository bookingRepository, Notifier notifier) {
        this.feedbackRepository = feedbackRepository; this.userRepository = userRepository;
        this.bookingRepository = bookingRepository; this.notifier = notifier;
    }

    public FeedbackComplaint submit(Long customerId, Long bookingId, String entryType, Integer rating, String comments) {
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found."));
        FeedbackComplaint fc = new FeedbackComplaint();
        fc.setCustomer(customer);
        if (bookingId != null) bookingRepository.findById(bookingId).ifPresent(fc::setBooking);
        fc.setEntryType(entryType); fc.setRating(rating); fc.setComments(comments);
        fc.setStatus("RATING".equalsIgnoreCase(entryType) ? "RESOLVED" : "OPEN");
        return feedbackRepository.save(fc);
    }

    public FeedbackComplaint resolve(Long id, String resolutionNotes) {
        FeedbackComplaint fc = feedbackRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Complaint not found."));
        fc.setStatus("RESOLVED"); fc.setResolutionNotes(resolutionNotes);
        FeedbackComplaint saved = feedbackRepository.save(fc);
        notifier.send(fc.getCustomer(), "SYSTEM", "Your complaint #" + fc.getId() + " has been resolved: " + resolutionNotes);
        return saved;
    }

    public List<FeedbackComplaint> getAll() { return feedbackRepository.findAllByOrderByIdDesc(); }
    public List<FeedbackComplaint> getByCustomer(Long customerId) { return feedbackRepository.findByCustomerIdOrderByIdDesc(customerId); }
}
