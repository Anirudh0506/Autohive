package com.autohive.payments.repo;

import com.autohive.payments.domain.Refund;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
    List<Refund> findByBookingId(UUID bookingId);
}
