package com.deep.studenthousing.service;

import com.deep.studenthousing.entity.Booking;
import com.deep.studenthousing.entity.BookingStatus;
import com.deep.studenthousing.entity.Property;
import com.deep.studenthousing.entity.RentalType;
import com.deep.studenthousing.entity.User;
import com.deep.studenthousing.repository.BookingRepository;
import com.deep.studenthousing.repository.PropertyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class BookingService {

    // Stops one student from tying up many calendars with requests nobody has answered yet.
    private static final int MAX_PENDING_PER_STUDENT = 5;

    private final BookingRepository bookingRepository;
    private final PropertyRepository propertyRepository;

    public BookingService(BookingRepository bookingRepository, PropertyRepository propertyRepository) {
        this.bookingRepository = bookingRepository;
        this.propertyRepository = propertyRepository;
    }

    public List<Booking> getBookingsForProperty(Long propertyId) {
        return bookingRepository.findByPropertyIdOrderByStartDateAsc(propertyId);
    }

    public List<Booking> getBookingsForStudent(User student) {
        return bookingRepository.findByStudentOrderByStartDateDesc(student);
    }

    // Map of propertyId -> number of PENDING bookings, for every property this
    // owner has. Used to show a notification dot on the owner's My Properties
    // dashboard without an extra query per row.
    public Map<Long, Long> getPendingBookingCountsByOwner(Long ownerId) {
        return bookingRepository.findByProperty_Owner_IdAndStatus(ownerId, BookingStatus.PENDING)
                .stream()
                .collect(Collectors.groupingBy(b -> b.getProperty().getId(), Collectors.counting()));
    }

    public boolean isAvailable(Long propertyId, LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null || startDate.isAfter(endDate)) {
            return false;
        }
        List<Booking> overlaps = bookingRepository.findOverlappingBookings(propertyId, startDate, endDate);
        return overlaps.isEmpty();
    }

    @Transactional
    public Booking createBooking(Property requested, User student, RentalType rentalType,
                                 LocalDate startDate, LocalDate endDate) {
        // Lock this property's row first. A second request for the same property waits here
        // until the first one is saved, so its overlap check below sees the first booking.
        Property property = propertyRepository.findByIdForUpdate(requested.getId())
                .orElseThrow(() -> new IllegalStateException("This property no longer exists."));

        if (bookingRepository.countByStudentAndStatus(student, BookingStatus.PENDING) >= MAX_PENDING_PER_STUDENT) {
            throw new IllegalStateException("You already have " + MAX_PENDING_PER_STUDENT
                    + " pending booking requests. Please wait for the owners to respond or withdraw one first.");
        }

        if (rentalType == RentalType.MONTHLY && !property.isAvailableMonthly()) {
            throw new IllegalStateException("This property is not available for monthly rental.");
        }
        if (rentalType == RentalType.DAILY && !property.isAvailableDaily()) {
            throw new IllegalStateException("This property is not available for daily rental.");
        }
        if (!isAvailable(property.getId(), startDate, endDate)) {
            throw new IllegalStateException("Selected dates are not available for this property.");
        }

        Booking booking = new Booking();
        booking.setProperty(property);
        booking.setStudent(student);
        booking.setRentalType(rentalType);
        booking.setStartDate(startDate);
        booking.setEndDate(endDate);
        // Requires the owner to approve before it's confirmed. It still blocks
        // the calendar for other students in the meantime (see findOverlappingBookings),
        // so two people can't be approved into the same dates.
        booking.setStatus(BookingStatus.PENDING);

        return bookingRepository.save(booking);
    }

    @Transactional
    public void approveBooking(Long bookingId, Long ownerId) {
        Booking booking = getOwnedBooking(bookingId, ownerId);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Only pending requests can be approved.");
        }
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
    }

    @Transactional
    public void rejectBooking(Long bookingId, Long ownerId) {
        Booking booking = getOwnedBooking(bookingId, ownerId);
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException("Only pending requests can be rejected.");
        }
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
    }

    private Booking getOwnedBooking(Long bookingId, Long ownerId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found"));
        if (!booking.getProperty().getOwner().getId().equals(ownerId)) {
            throw new IllegalStateException("Not authorized to manage this booking.");
        }
        return booking;
    }

    @Transactional
    public void cancelBooking(Long bookingId, Long requesterId) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new IllegalArgumentException("Booking not found"));

        boolean isStudent = booking.getStudent().getId().equals(requesterId);
        boolean isOwner = booking.getProperty().getOwner().getId().equals(requesterId);

        if (!isStudent && !isOwner) {
            throw new IllegalStateException("Not authorized to cancel this booking.");
        }
        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new IllegalStateException("This booking is already cancelled.");
        }
        // A student can only withdraw a request that is still pending; once the owner has
        // confirmed it, only the owner can cancel it.
        if (!isOwner && booking.getStatus() != BookingStatus.PENDING) {
            throw new IllegalStateException(
                    "Only pending requests can be withdrawn. Please contact the owner to cancel a confirmed booking.");
        }

        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.save(booking);
    }
}