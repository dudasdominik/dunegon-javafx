module com.example.dungeondude {
    requires javafx.controls;
    requires javafx.fxml;


    opens com.example.dungeondude to javafx.fxml;
    exports com.example.dungeondude;
}