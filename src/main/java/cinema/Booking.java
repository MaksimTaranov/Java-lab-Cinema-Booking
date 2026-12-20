package cinema;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public class Booking {

    private final String id;
    private final String userId;
    private final List<Seat> seats;
    private final Instant createdAt;
    private final Instant expiresAt;

    private volatile BookingStatus status;

    public Booking(String userId, List<Seat> seats, Duration reservationTime) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("Идентификатор пользователя не может быть пустым");
        }

        if (seats == null || seats.isEmpty()) {
            throw new IllegalArgumentException("Необходимо выбрать хотя бы одно место");
        }

        if (new HashSet<>(seats).size() != seats.size()) {
            throw new IllegalArgumentException("В бронировании есть повторяющиеся места");
        }

        if (reservationTime == null || reservationTime.isZero() || reservationTime.isNegative()) {
            throw new IllegalArgumentException("Время бронирования должно быть положительным");
        }

        this.id = UUID.randomUUID().toString();
        this.userId = userId;
        this.seats = Collections.unmodifiableList(new ArrayList<>(seats));
        this.createdAt = Instant.now();
        this.expiresAt = createdAt.plus(reservationTime);
        this.status = BookingStatus.RESERVED;
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public List<Seat> getSeats() {
        return seats;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public BookingStatus getStatus() {
        return status;
    }

    void setStatus(BookingStatus status) {
        this.status = status;
    }
}