package cinema;

public class BookingStatistics {

    private final long successfulBookings;
    private final long unsuccessfulBookings;

    public BookingStatistics(long successfulBookings, long unsuccessfulBookings) {
        this.successfulBookings = successfulBookings;
        this.unsuccessfulBookings = unsuccessfulBookings;
    }

    public long getSuccessfulBookings() {
        return successfulBookings;
    }

    public long getUnsuccessfulBookings() {
        return unsuccessfulBookings;
    }

    public long getTotalAttempts() {
        return successfulBookings + unsuccessfulBookings;
    }
}