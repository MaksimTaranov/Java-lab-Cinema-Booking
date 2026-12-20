package cinema;

import javax.swing.*;

public class Main {
    public static void main(String[] args){
        SwingUtilities.invokeLater(() -> {
            CinemaFrame frame = new CinemaFrame();
            frame.setVisible(true);
        });
    }
}
