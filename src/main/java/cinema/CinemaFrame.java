package cinema;

import javax.swing.*;
import javax.swing.Timer;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.Duration;
import java.util.*;
import java.util.List;

public class CinemaFrame extends JFrame {
    private final Set<Seat> selectedSeats = new LinkedHashSet<>();
    private static final Color FREE_COLOR = new Color(220, 252, 231);
    private static final Color RESERVED_COLOR = new Color(254, 240, 138);
    private static final Color CONFIRMED_COLOR = new Color(254, 202, 202);

    public CinemaFrame(){
        super("CinemaBooking");
        setSize(800, 600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        int k_row = 3;
        int k_col = 4;
        Hall hall = new Hall(k_row, k_col);
        BookingService bookingService = new BookingService(hall);
        JPanel panel = new JPanel(new GridLayout(k_row,k_col, 8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(16,16,16,16));
        JLabel selectionLabel = new JLabel("Место не выбрано");
        JLabel statisticsLabel = new JLabel();
        JButton bookingButton = new JButton("Забронировать");
        bookingButton.setEnabled(false);
        Map<Seat, JButton> seatButtons = new HashMap<>();

        for(int i = 1; i <= k_row; i++){
            for(int j = 1; j <= k_col; j++){
                int row = i;
                int seat = j;
                JButton button = new JButton(i + "-" + j);
                Seat hallSeat = hall.getSeat(row, seat);
                seatButtons.put(hallSeat, button);
                button.addActionListener(a -> {
                    if (selectedSeats.contains(hallSeat))
                        selectedSeats.remove(hallSeat);
                    else
                        selectedSeats.add(hallSeat);
                    refreshSeatButtons(bookingService, seatButtons);
                    selectionLabel.setText("Кол-во выбранных мест: " + selectedSeats.size());
                    bookingButton.setEnabled(!selectedSeats.isEmpty());
                });
                button.setOpaque(true);
                button.setForeground(Color.BLACK);
                panel.add(button);
            }
        }

        JButton confirmButton = new JButton("Подтвердить");
        JButton cancelButton = new JButton("Отменить");
        confirmButton.setEnabled(false);
        cancelButton.setEnabled(false);

        refreshSeatButtons(bookingService, seatButtons);

        DefaultListModel<Booking> bookingsModel = new DefaultListModel<>();
        JList<Booking> bookingJList = new JList<>(bookingsModel);
        DefaultListCellRenderer renderer = new DefaultListCellRenderer();

        bookingJList.addListSelectionListener(a -> {
            refreshBookingActions(bookingJList, confirmButton, cancelButton);
        });

        bookingJList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        bookingJList.setCellRenderer((list, booking, index, selected, focused) -> {
            renderer.getListCellRendererComponent(list, booking, index, selected, focused);
            renderer.setText(booking.getSeats() + "-" + booking.getStatus());
            return renderer;
        });

        bookingButton.addActionListener(a -> {
            try {
                Booking booking = bookingService.reserveSeats("user1", List.copyOf(selectedSeats), Duration.ofMinutes(2));
                bookingsModel.addElement(booking);
                bookingJList.setSelectedValue(booking, true);
                selectedSeats.clear();
                refreshSeatButtons(bookingService, seatButtons);
                bookingButton.setEnabled(false);
                selectionLabel.setText("Забронировано мест: " + booking.getSeats().size() + ". Срок брони - 2 минуты");
            }
            catch (IllegalArgumentException | IllegalStateException exc){
                selectionLabel.setText(exc.getMessage());
            }
            refreshStatistics(bookingService, statisticsLabel);
        });

        confirmButton.addActionListener(a -> {
            Booking booking = bookingJList.getSelectedValue();
            if (booking == null)
                return;

            if(bookingService.confirmBooking(booking.getId()))
                selectionLabel.setText("Бронь подтверждена");
            else
                selectionLabel.setText("Бронь уже нельзя подтвердить");

            refreshBookingActions(bookingJList, confirmButton, cancelButton);
            refreshSeatButtons(bookingService, seatButtons);
        });

        cancelButton.addActionListener(a -> {
            Booking booking = bookingJList.getSelectedValue();
            if(booking == null)
                return;

            if(bookingService.cancelBooking(booking.getId()))
                selectionLabel.setText("Бронь отменена");
            else
                selectionLabel.setText("Бронь уже нельзя отменить");

            refreshBookingActions(bookingJList, confirmButton, cancelButton);
            refreshSeatButtons(bookingService, seatButtons);
        });

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        buttonPanel.add(bookingButton);
        buttonPanel.add(confirmButton);
        buttonPanel.add(cancelButton);

        JPanel bookingPanel = new JPanel(new BorderLayout(0, 8));
        bookingPanel.setBorder(BorderFactory.createEmptyBorder(8, 16, 12, 16));

        selectionLabel.setHorizontalAlignment(SwingConstants.CENTER);

        bookingPanel.add(buttonPanel, BorderLayout.CENTER);
        bookingPanel.add(selectionLabel, BorderLayout.SOUTH);

        add(panel, BorderLayout.CENTER);
        add(bookingPanel, BorderLayout.SOUTH);
        add(statisticsLabel, BorderLayout.NORTH);
        add(new JScrollPane(bookingJList), BorderLayout.EAST);
        refreshStatistics(bookingService, statisticsLabel);

        Timer refreshTimer = new Timer(1000, a -> {
            refreshSeatButtons(bookingService,seatButtons);
            bookingJList.repaint();
            refreshBookingActions(bookingJList, confirmButton, cancelButton);
        });
        refreshTimer.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event){
                refreshTimer.stop();
                bookingService.close();
            }
        });
    }

    private void refreshSeatButtons(BookingService bookingService, Map<Seat, JButton> seatButtons){
        Map<Seat, BookingStatus> seatStatuses = new HashMap<>();
        List<Booking> bookings = bookingService.getAllBookings();
        for (Booking booking : bookings){
            BookingStatus currentStatus = booking.getStatus();
            if(currentStatus == BookingStatus.RESERVED || currentStatus == BookingStatus.CONFIRMED ){
                for(Seat seat : booking.getSeats()){
                    seatStatuses.put(seat, currentStatus);
                }
            }
        }

        for(var entry : seatButtons.entrySet()){
            Seat hallSeat = entry.getKey();
            JButton seatButton = entry.getValue();
            BookingStatus status = seatStatuses.get(hallSeat);
            String text = hallSeat.getRow() + "-" + hallSeat.getNumber();
            Color background = FREE_COLOR;

            if (status == BookingStatus.RESERVED){
                text += " (временно)";
                background = RESERVED_COLOR;
            }
            else if (status == BookingStatus.CONFIRMED) {
                text += " (подтверждено)";
                background = CONFIRMED_COLOR;
            }

            if(selectedSeats.contains(hallSeat))
                text = "✓ " + text;

            seatButton.setText(text);
            seatButton.setBackground(background);
        }
    }

    private void refreshStatistics(BookingService bookingService, JLabel statisticsLabel){
        BookingStatistics statistics = bookingService.getStatistics();
        long total = statistics.getTotalAttempts();
        long successful = statistics.getSuccessfulBookings();
        long unsuccessful = statistics.getUnsuccessfulBookings();
        statisticsLabel.setText("Попыток: " + total + " | Успешных: " + successful + " | Неуспешных: " + unsuccessful);
    }

    private void refreshBookingActions(JList<Booking> bookingJList, JButton confirmButton, JButton cancelButton){
        Booking selectedBooking = bookingJList.getSelectedValue();
        boolean canManange = selectedBooking != null
                && selectedBooking.getStatus() == BookingStatus.RESERVED;
        confirmButton.setEnabled(canManange);
        cancelButton.setEnabled(canManange);
    }
}

