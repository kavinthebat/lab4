package org.camping;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import org.camping.billing.CampingStore;
import org.camping.exception.PromoCodeExpiredException;
import org.camping.repository.SubscriptionRepository;
import org.camping.service.impl.*;
import org.camping.ui.MainController;

public class CampingApp extends Application {
    @Override public void start(Stage stage) {
        try {
            var repository = new SubscriptionRepository(SubscriptionRepository.FILE_URL);
            repository.initDatabase();
            var store = new CampingStore(repository,new EmailNotification(),new SmsNotification());
            DemoOrders.addMissing(store);
            var controller = new MainController(store);
            stage.setTitle("Аренда туристического снаряжения");
            stage.setScene(new Scene(controller.view(),1160,660));
            stage.show();
        } catch (RuntimeException | PromoCodeExpiredException e) {
            new Alert(Alert.AlertType.ERROR,e.getMessage()).showAndWait();
        }
    }
}
