package cinema;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class BookingServiceTest {

    @Test
    void shouldReserveAvailableSeats() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2), hall.getSeat(1, 3)),
                    Duration.ofMinutes(5)
            );

            assertEquals(BookingStatus.RESERVED, booking.getStatus());
            assertFalse(service.isSeatAvailable(hall.getSeat(1, 2)));
            assertFalse(service.isSeatAvailable(hall.getSeat(1, 3)));
        }
    }

    @Test
    void shouldNotAllowBookingOccupiedSeats() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMinutes(5)
            );

            assertThrows(IllegalStateException.class, () ->
                    service.reserveSeats(
                            "user2",
                            List.of(hall.getSeat(1, 2)),
                            Duration.ofMinutes(5)
                    )
            );
        }
    }

    @Test
    void shouldNotAllowNonAdjacentSeats() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            assertThrows(IllegalArgumentException.class, () ->
                    service.reserveSeats(
                            "user1",
                            List.of(hall.getSeat(1, 2), hall.getSeat(1, 4)),
                            Duration.ofMinutes(5)
                    )
            );
        }
    }

    @Test
    void shouldNotAllowSeatsFromDifferentRows() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            assertThrows(IllegalArgumentException.class, () ->
                    service.reserveSeats(
                            "user1",
                            List.of(hall.getSeat(1, 2), hall.getSeat(2, 2)),
                            Duration.ofMinutes(5)
                    )
            );
        }
    }

    @Test
    void shouldReleaseSeatsAfterCancellation() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMinutes(5)
            );

            boolean cancelled = service.cancelBooking(booking.getId());

            assertTrue(cancelled);
            assertEquals(BookingStatus.CANCELLED, booking.getStatus());
            assertTrue(service.isSeatAvailable(hall.getSeat(1, 2)));
        }
    }

    @Test
    void shouldKeepSeatsOccupiedAfterConfirmation() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMinutes(5)
            );

            assertTrue(service.confirmBooking(booking.getId()));
            assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
            assertFalse(service.isSeatAvailable(hall.getSeat(1, 2)));

            assertFalse(service.cancelBooking(booking.getId()));
        }
    }

    @Test
    void shouldReleaseSeatsAfterReservationExpires() throws InterruptedException {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMillis(1)
            );

            Thread.sleep(20);

            assertFalse(service.confirmBooking(booking.getId()));
            assertEquals(BookingStatus.EXPIRED, booking.getStatus());
            assertTrue(service.isSeatAvailable(hall.getSeat(1, 2)));
        }
    }

    @Test
    void twoUsersCannotBookSameSeatAtTheSameTime() throws Exception {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Seat seat = hall.getSeat(1, 5);

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);

            ExecutorService executor = Executors.newFixedThreadPool(2);

            try {
                Future<Boolean> firstUser = executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    try {
                        service.reserveSeats(
                                "user1",
                                List.of(seat),
                                Duration.ofMinutes(5)
                        );
                        return true;
                    } catch (IllegalStateException e) {
                        return false;
                    }
                });

                Future<Boolean> secondUser = executor.submit(() -> {
                    ready.countDown();
                    start.await();

                    try {
                        service.reserveSeats(
                                "user2",
                                List.of(seat),
                                Duration.ofMinutes(5)
                        );
                        return true;
                    } catch (IllegalStateException e) {
                        return false;
                    }
                });

                assertTrue(ready.await(5, TimeUnit.SECONDS));
                start.countDown();

                boolean firstResult = firstUser.get();
                boolean secondResult = secondUser.get();

                assertNotEquals(firstResult, secondResult);
            } finally {
                executor.shutdownNow();
            }
        }
    }

    @Test
    void shouldNotAllowDuplicateSeats() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Seat seat = hall.getSeat(1, 2);

            assertThrows(IllegalArgumentException.class, () ->
                    service.reserveSeats(
                            "user1",
                            List.of(seat, seat),
                            Duration.ofMinutes(5)
                    )
            );
        }
    }

    @Test
    void shouldNotConfirmBookingTwice() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMinutes(5)
            );

            assertTrue(service.confirmBooking(booking.getId()));
            assertFalse(service.confirmBooking(booking.getId()));
        }
    }

    @Test
    void shouldAutomaticallyExpireReservation() throws InterruptedException {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMillis(100)
            );

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);

            while (booking.getStatus() == BookingStatus.RESERVED
                    && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }

            assertEquals(BookingStatus.EXPIRED, booking.getStatus());
            assertTrue(service.isSeatAvailable(hall.getSeat(1, 2)));

            Booking secondBooking = service.reserveSeats(
                    "user2",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMinutes(5)
            );

            assertEquals(BookingStatus.RESERVED, secondBooking.getStatus());
        }
    }

    @Test
    void shouldNotExpireConfirmedBooking() throws InterruptedException {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMillis(100)
            );

            assertTrue(service.confirmBooking(booking.getId()));

            Thread.sleep(250);

            assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
            assertFalse(service.isSeatAvailable(hall.getSeat(1, 2)));
        }
    }

    @Test
    void shouldNotExpireCancelledBooking() throws InterruptedException {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking booking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMillis(100)
            );

            assertTrue(service.cancelBooking(booking.getId()));

            Thread.sleep(250);

            assertEquals(BookingStatus.CANCELLED, booking.getStatus());
            assertTrue(service.isSeatAvailable(hall.getSeat(1, 2)));
        }
    }

    @Test
    void shouldCountSuccessfulAndUnsuccessfulBookings() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMinutes(5)
            );

            assertThrows(IllegalStateException.class, () ->
                    service.reserveSeats(
                            "user2",
                            List.of(hall.getSeat(1, 2)),
                            Duration.ofMinutes(5)
                    )
            );

            BookingStatistics statistics = service.getStatistics();

            assertEquals(1, statistics.getSuccessfulBookings());
            assertEquals(1, statistics.getUnsuccessfulBookings());
            assertEquals(2, statistics.getTotalAttempts());
        }
    }

    @Test
    void shouldNotCountConfirmationAndCancellationAsNewAttempts() {
        Hall hall = new Hall(5, 10);

        try (BookingService service = new BookingService(hall)) {
            Booking firstBooking = service.reserveSeats(
                    "user1",
                    List.of(hall.getSeat(1, 2)),
                    Duration.ofMinutes(5)
            );

            Booking secondBooking = service.reserveSeats(
                    "user2",
                    List.of(hall.getSeat(1, 3)),
                    Duration.ofMinutes(5)
            );

            service.confirmBooking(firstBooking.getId());
            service.cancelBooking(secondBooking.getId());

            BookingStatistics statistics = service.getStatistics();

            assertEquals(2, statistics.getSuccessfulBookings());
            assertEquals(0, statistics.getUnsuccessfulBookings());
            assertEquals(2, statistics.getTotalAttempts());
        }
    }
}