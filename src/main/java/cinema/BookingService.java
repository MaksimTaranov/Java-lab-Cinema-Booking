package cinema;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

public class BookingService implements AutoCloseable {

    private final Hall hall;
    private final Map<Seat, String> occupiedSeats;
    private final Map<String, Booking> bookings;
    private final Map<String, ScheduledFuture<?>> expirationTasks;
    private final ScheduledExecutorService expirationScheduler;

    private long successfulBookings;
    private long unsuccessfulBookings;

    private boolean closed;

    public BookingService(Hall hall) {
        if (hall == null) {
            throw new IllegalArgumentException("Зал не может быть пустым");
        }

        this.hall = hall;
        this.occupiedSeats = new HashMap<>();
        this.bookings = new HashMap<>();
        this.expirationTasks = new HashMap<>();

        ThreadFactory threadFactory = task -> {
            Thread thread = new Thread(task, "booking-expiration");
            thread.setDaemon(true);
            return thread;
        };

        this.expirationScheduler =
                Executors.newSingleThreadScheduledExecutor(threadFactory);
    }

    public synchronized Booking reserveSeats(
            String userId,
            List<Seat> requestedSeats,
            Duration reservationTime) {

        try {
            if (closed) {
                throw new IllegalStateException("Сервис бронирования уже закрыт");
            }

            releaseExpiredBookings();

            if (requestedSeats == null || requestedSeats.isEmpty()) {
                throw new IllegalArgumentException("Необходимо выбрать места");
            }

            List<Seat> selectedSeats = new ArrayList<>(requestedSeats);
            selectedSeats.sort(Comparator.comparingInt(Seat::getNumber));

            if (new HashSet<>(selectedSeats).size() != selectedSeats.size()) {
                throw new IllegalArgumentException(
                        "В бронировании есть повторяющиеся места");
            }

            int row = selectedSeats.get(0).getRow();

            for (int i = 0; i < selectedSeats.size(); i++) {
                Seat seat = selectedSeats.get(i);

                if (seat.getRow() != row) {
                    throw new IllegalArgumentException(
                            "Можно бронировать места только в одном ряду");
                }

                if (i > 0 && seat.getNumber()
                        != selectedSeats.get(i - 1).getNumber() + 1) {
                    throw new IllegalArgumentException(
                            "Места должны быть соседними");
                }

                Seat hallSeat = hall.getSeat(seat.getRow(), seat.getNumber());

                if (!hallSeat.equals(seat)) {
                    throw new IllegalArgumentException(
                            "Место не принадлежит этому залу");
                }

                if (occupiedSeats.containsKey(seat)) {
                    throw new IllegalStateException(
                            "Одно или несколько мест уже заняты");
                }
            }

            Booking booking = new Booking(
                    userId,
                    selectedSeats,
                    reservationTime
            );

            long delay = Math.max(1, reservationTime.toMillis());

            ScheduledFuture<?> expirationTask = expirationScheduler.schedule(
                    () -> expireBooking(booking.getId()),
                    delay,
                    TimeUnit.MILLISECONDS
            );

            for (Seat seat : selectedSeats) {
                occupiedSeats.put(seat, booking.getId());
            }

            bookings.put(booking.getId(), booking);
            expirationTasks.put(booking.getId(), expirationTask);

            successfulBookings++;

            return booking;

        } catch (RuntimeException exception) {
            unsuccessfulBookings++;
            throw exception;
        }
    }

    public synchronized boolean confirmBooking(String bookingId) {
        releaseExpiredBookings();

        Booking booking = bookings.get(bookingId);

        if (booking == null || booking.getStatus() != BookingStatus.RESERVED) {
            return false;
        }

        booking.setStatus(BookingStatus.CONFIRMED);
        cancelExpirationTask(bookingId);

        return true;
    }

    public synchronized boolean cancelBooking(String bookingId) {
        releaseExpiredBookings();

        Booking booking = bookings.get(bookingId);

        if (booking == null || booking.getStatus() != BookingStatus.RESERVED) {
            return false;
        }

        booking.setStatus(BookingStatus.CANCELLED);
        cancelExpirationTask(bookingId);
        releaseSeats(booking);

        return true;
    }

    public synchronized boolean expireBooking(String bookingId) {
        Booking booking = bookings.get(bookingId);

        if (booking == null || booking.getStatus() != BookingStatus.RESERVED) {
            return false;
        }

        if (Instant.now().isBefore(booking.getExpiresAt())) {
            return false;
        }

        expireBookingInternal(booking);
        return true;
    }

    private void releaseExpiredBookings() {
        Instant now = Instant.now();

        for (Booking booking : bookings.values()) {
            if (booking.getStatus() == BookingStatus.RESERVED
                    && !now.isBefore(booking.getExpiresAt())) {
                expireBookingInternal(booking);
            }
        }
    }

    private void expireBookingInternal(Booking booking) {
        booking.setStatus(BookingStatus.EXPIRED);
        cancelExpirationTask(booking.getId());
        releaseSeats(booking);
    }

    private void cancelExpirationTask(String bookingId) {
        ScheduledFuture<?> task = expirationTasks.remove(bookingId);

        if (task != null) {
            task.cancel(false);
        }
    }

    private void releaseSeats(Booking booking) {
        for (Seat seat : booking.getSeats()) {
            occupiedSeats.remove(seat, booking.getId());
        }
    }

    public synchronized boolean isSeatAvailable(Seat seat) {
        if (seat == null) {
            throw new IllegalArgumentException("Место не может быть пустым");
        }

        releaseExpiredBookings();

        return hall.getSeat(seat.getRow(), seat.getNumber()).equals(seat)
                && !occupiedSeats.containsKey(seat);
    }

    public synchronized Optional<Booking> getBooking(String bookingId) {
        return Optional.ofNullable(bookings.get(bookingId));
    }

    public synchronized List<Booking> getAllBookings() {
        return Collections.unmodifiableList(
                new ArrayList<>(bookings.values()));
    }

    public synchronized BookingStatistics getStatistics() {
        return new BookingStatistics(
                successfulBookings,
                unsuccessfulBookings
        );
    }

    @Override
    public synchronized void close() {
        if (!closed) {
            closed = true;
            expirationScheduler.shutdownNow();
            expirationTasks.clear();
        }
    }
}