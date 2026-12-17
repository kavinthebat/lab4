package org.camping.ui;

import java.math.BigDecimal;
import java.util.function.Function;
import java.util.stream.Collectors;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import org.camping.billing.CampingStore;
import org.camping.model.*;
import org.camping.exception.*;

public class MainController {
    private final CampingStore store;
    private final TableView<Client> table = new TableView<>(FXCollections.observableArrayList());
    private final TextField email = new TextField(), phone = new TextField(), owner = new TextField();
    private final TextField price = new TextField(), balance = new TextField("20000"), kits = new TextField("1");
    private final TextField paymentEmail = new TextField();
    private final ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList("Личная","Корпоративная"));
    private final ComboBox<Tariff> tariff = new ComboBox<>(FXCollections.observableArrayList(Tariff.values()));
    private final CheckBox summer = new CheckBox("Летний спальник (+400 ₽)");
    private final CheckBox winter = new CheckBox("Зимний спальник (+600 ₽)");
    private final Label stats = new Label();
    private final TextArea clientPhones = new TextArea();

    public MainController(CampingStore store) { this.store = store; }

    private void column(String title, double width, Function<Client,String> value) {
        TableColumn<Client,String> col = new TableColumn<>(title);
        col.setPrefWidth(width);
        col.setCellValueFactory(row -> new ReadOnlyStringWrapper(value.apply(row.getValue())));
        table.getColumns().add(col);
    }

    public Parent view() {
        TableColumn<Client, Void> indexCol = new TableColumn<>("№");

        indexCol.setPrefWidth(45);
        indexCol.setSortable(false);

        indexCol.setCellFactory(col -> new TableCell<Client, Void>() {
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty ? null : String.valueOf(getIndex() + 1));
            }
        });

        table.getColumns().add(indexCol);
        column("Email",165,Client::email);
        column("Телефон",115,Client::phone);
        column("Владелец",135,c -> c.order().getOwner());
        column("Тип",115,c -> c.order() instanceof CorporateTent ? "Корпоративная" : "Личная");
        column("Тариф",85,c -> c.order().getTariff().name());
        column("К оплате, ₽",95,c -> c.order().calculateBillingPrice().toPlainString());
        column("Спальники",145,c -> c.order().getBags().isEmpty() ? "—" : c.order().getBags().stream()
                .map(SleepingBag::name).collect(Collectors.joining(", ")));
        column("Баланс, ₽",95,c -> c.order().getBalance().toPlainString());
        table.setPlaceholder(new Label("Зарегистрируйте первого клиента"));
        table.getSelectionModel().selectedItemProperty().addListener((obs,old,row) -> {
            if (row != null) paymentEmail.setText(row.email());
        });
        type.setValue("Личная");
        tariff.setValue(Tariff.DOUBLE);
        kits.disableProperty().bind(type.valueProperty().isEqualTo("Личная"));
        phone.setPromptText("+79991234567");
        Button register = new Button("Зарегистрировать");
        register.setOnAction(event -> register());
        VBox form = new VBox(4,new Label("Новый заказ"),new Label("Email"),email,new Label("Телефон"),phone,
                new Label("Владелец / компания"),owner,new Label("Тип заказа"),type,new Label("Тариф"),tariff,
                new Label("Базовая цена, ₽"),price,new Label("Начальный баланс, ₽"),balance,
                new Label("Количество комплектов"),kits,summer,winter,register);
        form.setPadding(new Insets(12));
        ScrollPane sidebar = new ScrollPane(form);
        sidebar.setFitToWidth(true);
        sidebar.setPrefWidth(245);
        paymentEmail.setPromptText("Email клиента");
        Button pay = new Button("Провести оплату");
        pay.setOnAction(event -> pay());
        HBox bar = new HBox(10,new Label("Оплата заказа"),paymentEmail,pay);
        bar.setPadding(new Insets(12));
        clientPhones.setEditable(false);
        clientPhones.setWrapText(true);
        clientPhones.setPrefRowCount(2);
        clientPhones.setPromptText("Номера всех клиентов");
        VBox footer = new VBox(6, stats, new Label("Номера всех клиентов:"), clientPhones);
        footer.setPadding(new Insets(12));
        BorderPane root = new BorderPane(table,bar,sidebar,footer,null);
        refresh();
        return root;
    }

    private void refresh() {
        table.getItems().setAll(store.getAllSubscriptions());
        stats.setText("Активных клиентов: " + table.getItems().size()
                + "     Прогнозируемая выручка: " + store.calculateTotalRevenue() + " ₽");
        clientPhones.setText(table.getItems().stream()
                .map(Client::phone)
                .filter(p -> p != null && !p.isBlank())
                .collect(Collectors.joining(", ")));
    }
    private BigDecimal number(TextField field) {
        return new BigDecimal(field.getText().trim().replace(',', '.'));
    }
    private void register() {
        try {
            String name = owner.getText().trim();
            Tent order = type.getValue().equals("Корпоративная")
                    ? new CorporateTent(name,number(price),tariff.getValue(),number(balance),Integer.parseInt(kits.getText().trim()))
                    : new UserTent(name,number(price),tariff.getValue(),number(balance));
            if (summer.isSelected()) order.addBag(new SleepingBag("Летний",BigDecimal.valueOf(400),false));
            if (winter.isSelected()) order.addBag(new SleepingBag("Зимний",BigDecimal.valueOf(400),true));
            store.registerSubscription(email.getText().trim(),phone.getText().trim(),order);
            email.clear(); phone.clear(); owner.clear(); price.clear();
            balance.setText("20000"); kits.setText("1"); type.setValue("Личная"); tariff.setValue(Tariff.DOUBLE);
            summer.setSelected(false); winter.setSelected(false);
            refresh();
        } catch (NumberFormatException e) {
            alert(Alert.AlertType.WARNING,"Введите цены и баланс числами, а количество комплектов — целым числом.");
        } catch (DuplicateSubscriptionException | PromoCodeExpiredException | RuntimeException e) {
            alert(Alert.AlertType.ERROR,e.getMessage());
        }
    }
    private void pay() {
        try {
            String id = paymentEmail.getText().trim();
            if (id.isEmpty()) { alert(Alert.AlertType.WARNING,"Выберите строку или введите email."); return; }
            BigDecimal amount = store.processPaymentByEmail(id);
            refresh();
            alert(Alert.AlertType.INFORMATION,"Списано " + amount + " ₽. Email и SMS выведены в консоль.");
        } catch (SubscriptionNotFoundException | InsufficientFundsException | PromoCodeExpiredException | RuntimeException e) {
            alert(Alert.AlertType.ERROR,e.getMessage());
        }
    }
    private void alert(Alert.AlertType type,String message) {
        Alert dialog = new Alert(type,message);
        dialog.setHeaderText(null);
        dialog.showAndWait();
    }
}
