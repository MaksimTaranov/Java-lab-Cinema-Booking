package cinema;

import java.util.Objects;

public class Seat {

    private final int row;
    private final int number;

    public Seat(int row, int number) {
        if (row <= 0 || number <= 0) {
            throw new IllegalArgumentException("Номер ряда и места должен быть положительным");
        }

        this.row = row;
        this.number = number;
    }

    public int getRow() {
        return row;
    }

    public int getNumber() {
        return number;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }

        if (!(obj instanceof Seat)) {
            return false;
        }

        Seat seat = (Seat) obj;
        return row == seat.row && number == seat.number;
    }

    @Override
    public int hashCode() {
        return Objects.hash(row, number);
    }

    @Override
    public String toString() {
        return "Ряд " + row + ", место " + number;
    }
}