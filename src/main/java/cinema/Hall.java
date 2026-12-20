package cinema;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Hall {

    private final int rowCount;
    private final int seatsPerRow;
    private final List<List<Seat>> seats;

    public Hall(int rowCount, int seatsPerRow) {
        if (rowCount <= 0 || seatsPerRow <= 0) {
            throw new IllegalArgumentException("Количество рядов и мест должно быть положительным");
        }

        this.rowCount = rowCount;
        this.seatsPerRow = seatsPerRow;
        this.seats = new ArrayList<>();

        for (int row = 1; row <= rowCount; row++) {
            List<Seat> currentRow = new ArrayList<>();

            for (int number = 1; number <= seatsPerRow; number++) {
                currentRow.add(new Seat(row, number));
            }

            seats.add(Collections.unmodifiableList(currentRow));
        }
    }

    public Seat getSeat(int row, int number) {
        if (row < 1 || row > rowCount ||
                number < 1 || number > seatsPerRow) {
            throw new IllegalArgumentException("Такого места в зале нет");
        }

        return seats.get(row - 1).get(number - 1);
    }

    public List<Seat> getSeatsInRow(int row) {
        if (row < 1 || row > rowCount) {
            throw new IllegalArgumentException("Такого ряда в зале нет");
        }

        return seats.get(row - 1);
    }

    public List<Seat> getAllSeats() {
        List<Seat> allSeats = new ArrayList<>();

        for (List<Seat> currentRow : seats) {
            allSeats.addAll(currentRow);
        }

        return Collections.unmodifiableList(allSeats);
    }

    public int getRowCount() {
        return rowCount;
    }

    public int getSeatsPerRow() {
        return seatsPerRow;
    }
}