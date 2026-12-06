package com.driveeasy.crfms.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "rental_agreements")
public class RentalAgreement {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String agreementNumber;
    @OneToOne(fetch = FetchType.EAGER) @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;
    @Column(length = 2000)
    private String termsText;
    private boolean acceptedByCustomer = false;
    private LocalDateTime acceptedAt;

    public RentalAgreement() {}
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAgreementNumber() { return agreementNumber; }
    public void setAgreementNumber(String agreementNumber) { this.agreementNumber = agreementNumber; }
    public Booking getBooking() { return booking; }
    public void setBooking(Booking booking) { this.booking = booking; }
    public String getTermsText() { return termsText; }
    public void setTermsText(String termsText) { this.termsText = termsText; }
    public boolean isAcceptedByCustomer() { return acceptedByCustomer; }
    public void setAcceptedByCustomer(boolean acceptedByCustomer) { this.acceptedByCustomer = acceptedByCustomer; }
    public LocalDateTime getAcceptedAt() { return acceptedAt; }
    public void setAcceptedAt(LocalDateTime acceptedAt) { this.acceptedAt = acceptedAt; }
}
