package com.example;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.text.Font;
import javafx.scene.paint.Color;
import javafx.scene.text.FontWeight;
import javafx.scene.control.Alert;
import javafx.scene.control.PasswordField;

import java.util.*;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class TypingSpeedFinalFX extends Application {

    private String[] subjects = {
        "The cat", "A programmer", "My friend", "The robot", "An artist", "The explorer", "A teacher", "The chef"
    };
    private String[] verbs = {
        "writes", "jumps over", "creates", "solves", "explores", "paints", "cooks", "teaches"
    };
    private String[] objects = {
        "a bug", "the code", "a puzzle", "the canvas", "a mountain", "a masterpiece", "a delicious meal", "an important lesson"
    };

    private String currentText;
    private long startTime;
    private boolean timerStarted = false;
    private boolean testEnded = false;
    private Timer timer;
    private boolean isDarkTheme = true;

    private TextArea sentenceArea;
    private TextArea inputArea;
    private Label wpmLabel, accuracyLabel, charCountLabel, mistakeLabel, timeLabel;
    private Button startButton, themeToggleButton;
    private VBox layout;
    private VBox scoreboard;

    private Connection conn;
    private Statement stmt;
    private int currentUserId;

    @Override
    public void start(Stage primaryStage) {
        initDB();
        createLoginUI(primaryStage);
    }

    private void initDB() {
        try {
            conn = DriverManager.getConnection("jdbc:sqlite:typing.db");
            stmt = conn.createStatement();
            stmt.execute("CREATE TABLE IF NOT EXISTS users (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "username TEXT UNIQUE NOT NULL, " +
                    "password TEXT NOT NULL)");
            stmt.execute("CREATE TABLE IF NOT EXISTS tests (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "user_id INTEGER NOT NULL, " +
                    "wpm DOUBLE NOT NULL, " +
                    "accuracy DOUBLE NOT NULL, " +
                    "mistakes INTEGER NOT NULL, " +
                    "timestamp DATETIME DEFAULT CURRENT_TIMESTAMP, " +
                    "FOREIGN KEY (user_id) REFERENCES users (id))");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void createLoginUI(Stage primaryStage) {
        Label title = new Label("Typing Speed Tester - Login/Register");
        title.setFont(Font.font("Verdana", FontWeight.BOLD, 24));
        title.setTextFill(Color.LIGHTGRAY);

        TextField usernameField = new TextField();
        usernameField.setPromptText("Username");
        usernameField.setFont(Font.font("Verdana", 16));
        usernameField.setPrefWidth(300);

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        passwordField.setFont(Font.font("Verdana", 16));
        passwordField.setPrefWidth(300);

        Button loginButton = new Button("Login");
        loginButton.setFont(Font.font("Verdana", FontWeight.BOLD, 16));
        loginButton.setPrefWidth(300);
        loginButton.setOnAction(e -> handleLogin(usernameField.getText(), passwordField.getText(), primaryStage));

        Button registerButton = new Button("Register");
        registerButton.setFont(Font.font("Verdana", FontWeight.BOLD, 16));
        registerButton.setPrefWidth(300);
        registerButton.setOnAction(e -> handleRegister(usernameField.getText(), passwordField.getText(), primaryStage));

        VBox loginVBox = new VBox(20, title, usernameField, passwordField, loginButton, registerButton);
        loginVBox.setAlignment(Pos.CENTER);
        loginVBox.setPadding(new Insets(50));
        loginVBox.setStyle("-fx-background-color: #121212;");

        Scene loginScene = new Scene(loginVBox, 800, 600);
        primaryStage.setTitle("Typing Speed Tester - Login");
        primaryStage.setScene(loginScene);
        primaryStage.show();
    }

    private void handleLogin(String username, String password, Stage primaryStage) {
        if (username.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Please enter username and password.");
            return;
        }
        try {
            PreparedStatement ps = conn.prepareStatement("SELECT id FROM users WHERE username = ? AND password = ?");
            ps.setString(1, username);
            ps.setString(2, password);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                currentUserId = rs.getInt(1);
                initTypingUI();
                Scene mainScene = new Scene(layout, 800, 600);
                primaryStage.setTitle("Typing Speed Tester - Luxe Edition");
                primaryStage.setScene(mainScene);
            } else {
                showAlert(Alert.AlertType.ERROR, "Invalid username or password.");
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Database error occurred.");
        }
    }

    private void handleRegister(String username, String password, Stage primaryStage) {
        if (username.isEmpty() || password.isEmpty()) {
            showAlert(Alert.AlertType.ERROR, "Please enter username and password.");
            return;
        }
        try {
            // Check if user exists
            PreparedStatement checkPs = conn.prepareStatement("SELECT COUNT(*) FROM users WHERE username = ?");
            checkPs.setString(1, username);
            ResultSet checkRs = checkPs.executeQuery();
            checkRs.next();
            if (checkRs.getInt(1) > 0) {
                showAlert(Alert.AlertType.ERROR, "Username already exists.");
                return;
            }

            // Insert new user
            PreparedStatement insertPs = conn.prepareStatement("INSERT INTO users (username, password) VALUES (?, ?)");
            insertPs.setString(1, username);
            insertPs.setString(2, password);
            insertPs.executeUpdate();

            // Get the new user ID
            PreparedStatement getIdPs = conn.prepareStatement("SELECT id FROM users WHERE username = ?");
            getIdPs.setString(1, username);
            ResultSet idRs = getIdPs.executeQuery();
            if (idRs.next()) {
                currentUserId = idRs.getInt(1);
                showAlert(Alert.AlertType.INFORMATION, "Registration successful! Logging in...");
                initTypingUI();
                Scene mainScene = new Scene(layout, 800, 600);
                primaryStage.setTitle("Typing Speed Tester - Luxe Edition");
                primaryStage.setScene(mainScene);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Registration failed. Database error.");
        }
    }

    private void showAlert(Alert.AlertType type, String message) {
        Alert alert = new Alert(type, message);
        alert.showAndWait();
    }

    private void initTypingUI() {
        sentenceArea = new TextArea();
        sentenceArea.setEditable(false);
        sentenceArea.setWrapText(true);
        sentenceArea.setFont(Font.font("Georgia", FontWeight.BOLD, 16));  // Slightly smaller font for longer text

        inputArea = new TextArea();
        inputArea.setWrapText(true);
        inputArea.setFont(Font.font("Georgia", 14));  // Adjusted for readability
        inputArea.setDisable(true);

        wpmLabel = createStatLabel("WPM: ");
        accuracyLabel = createStatLabel("Accuracy: ");
        charCountLabel = createStatLabel("Characters Typed: ");
        mistakeLabel = createStatLabel("Mistakes: ");
        timeLabel = createStatLabel("Time: 0.0 sec");

        startButton = new Button("Start");
        startButton.setFont(Font.font("Verdana", FontWeight.BOLD, 16));
        startButton.setOnAction(e -> startTest());

        themeToggleButton = new Button("Toggle Theme");
        themeToggleButton.setFont(Font.font("Verdana", FontWeight.BOLD, 14));
        themeToggleButton.setOnAction(e -> toggleTheme());

        inputArea.setOnKeyTyped(e -> {
            if (testEnded) return;
            if (!timerStarted) {
                startTime = System.currentTimeMillis();
                startTimer();
                timerStarted = true;
            }
            updateLiveStats();
        });

        inputArea.setOnKeyPressed(e -> {
            switch (e.getCode()) {
                case ENTER:
                    if (!testEnded) {
                        endTest();
                    }
                    break;
                default:
                    break;
            }
        });

        VBox statsBox = new VBox(8, wpmLabel, accuracyLabel, charCountLabel, mistakeLabel, timeLabel);
        VBox leftControls = new VBox(10, themeToggleButton, startButton);
        leftControls.setAlignment(Pos.BOTTOM_LEFT);
        leftControls.setPadding(new Insets(10));

        scoreboard = new VBox(10);
        scoreboard.setAlignment(Pos.BOTTOM_RIGHT);
        scoreboard.setPadding(new Insets(10));
        updateScoreboard();

        BorderPane bottomPane = new BorderPane();
        bottomPane.setLeft(leftControls);
        bottomPane.setRight(scoreboard);

        layout = new VBox(15, sentenceArea, inputArea, statsBox, bottomPane);
        layout.setPadding(new Insets(25));

        applyDarkTheme();
    }

    private Label createStatLabel(String text) {
        Label label = new Label(text);
        label.setFont(Font.font("Verdana", FontWeight.SEMI_BOLD, 16));
        return label;
    }

    private String generateParagraph() {
        Random rand = new Random();
        StringBuilder paragraph = new StringBuilder();
        int numSentences = 5 + rand.nextInt(3);  // 5-7 sentences for a full paragraph
        for (int i = 0; i < numSentences; i++) {
            String sentence = subjects[rand.nextInt(subjects.length)] + " " +
                              verbs[rand.nextInt(verbs.length)] + " " +
                              objects[rand.nextInt(objects.length)];
            if (i == numSentences - 1) {
                sentence += ".";
            } else {
                sentence += ". ";
            }
            paragraph.append(sentence);
        }
        return paragraph.toString();
    }

    private void startTest() {
        currentText = generateParagraph();
        sentenceArea.setText(currentText);
        inputArea.clear();
        inputArea.setDisable(false);
        inputArea.requestFocus();
        timerStarted = false;
        testEnded = false;

        wpmLabel.setText("WPM: ");
        accuracyLabel.setText("Accuracy: ");
        charCountLabel.setText("Characters Typed: ");
        mistakeLabel.setText("Mistakes: ");
        timeLabel.setText("Time: 0.0 sec");

        if (timer != null) {
            timer.cancel();
        }
    }

    private void startTimer() {
        timer = new Timer();
        timer.scheduleAtFixedRate(new TimerTask() {
            public void run() {
                Platform.runLater(() -> updateLiveStats());
            }
        }, 0, 1000);
    }

    private void updateLiveStats() {
        if (testEnded) return;

        long currentTime = System.currentTimeMillis();
        double timeTaken = (currentTime - startTime) / 1000.0;
        String userInput = inputArea.getText();  // No trim to preserve exact spacing for accuracy
        String[] words = currentText.split("\\s+");  // Split on whitespace for word count
        int wordCount = words.length;
        double wpm = wordCount > 0 && timeTaken > 0 ? (wordCount / timeTaken) * 60 : 0;

        int correctChars = 0;
        int mistakes = 0;
        int totalChars = Math.min(userInput.length(), currentText.length());

        for (int i = 0; i < totalChars; i++) {
            if (userInput.charAt(i) == currentText.charAt(i)) {
                correctChars++;
            } else {
                mistakes++;
            }
        }
        mistakes += Math.abs(userInput.length() - currentText.length());

        double accuracy = currentText.length() > 0 ? (correctChars * 100.0) / currentText.length() : 0;

        wpmLabel.setText(String.format("WPM: %.2f", wpm));
        accuracyLabel.setText(String.format("Accuracy: %.2f%%", accuracy));
        charCountLabel.setText("Characters Typed: " + userInput.length());
        mistakeLabel.setText("Mistakes: " + mistakes);
        timeLabel.setText(String.format("Time: %.1f sec", timeTaken));
    }

    private void endTest() {
        testEnded = true;
        inputArea.setDisable(true);
        if (timer != null) timer.cancel();

        updateLiveStats(); // Ensure final stats are updated

        double currentWpm = Double.parseDouble(wpmLabel.getText().replace("WPM: ", ""));
        double currentAccuracy = Double.parseDouble(accuracyLabel.getText().replace("Accuracy: ", "").replace("%", ""));
        int currentMistakes = Integer.parseInt(mistakeLabel.getText().replace("Mistakes: ", ""));

        try {
            // Save to database
            PreparedStatement savePs = conn.prepareStatement("INSERT INTO tests (user_id, wpm, accuracy, mistakes) VALUES (?, ?, ?, ?)");
            savePs.setInt(1, currentUserId);
            savePs.setDouble(2, currentWpm);
            savePs.setDouble(3, currentAccuracy);
            savePs.setInt(4, currentMistakes);
            savePs.executeUpdate();

            // Compare with previous test
            PreparedStatement compPs = conn.prepareStatement("SELECT wpm FROM tests WHERE user_id = ? ORDER BY id DESC LIMIT 2");
            compPs.setInt(1, currentUserId);
            ResultSet compRs = compPs.executeQuery();
            double lastWpm = -1;
            if (compRs.next()) {
                // First is current
                if (compRs.next()) {
                    lastWpm = compRs.getDouble("wpm");
                }
            }

            if (lastWpm == -1) {
                showAlert(Alert.AlertType.INFORMATION, "Congratulations on your first test!");
            } else {
                double improvement = ((currentWpm - lastWpm) / lastWpm) * 100;
                if (improvement > 0) {
                    showAlert(Alert.AlertType.INFORMATION, String.format("Congratulations! You improved by %.2f%% compared to your last attempt.", improvement));
                } else {
                    showAlert(Alert.AlertType.WARNING, "Try again to beat your last score!");
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            showAlert(Alert.AlertType.ERROR, "Failed to save test results.");
        }

        updateScoreboard();
    }

    private void updateScoreboard() {
        scoreboard.getChildren().clear();
        Label title = new Label("🏆 Scoreboard");
        title.setFont(Font.font("Verdana", FontWeight.BOLD, 16));
        title.setTextFill(isDarkTheme ? Color.LIGHTGRAY : Color.DARKSLATEGRAY);
        scoreboard.getChildren().add(title);

        try {
            PreparedStatement ps = conn.prepareStatement("SELECT wpm, accuracy, mistakes, timestamp FROM tests WHERE user_id = ? ORDER BY id DESC LIMIT 5");
            ps.setInt(1, currentUserId);
            ResultSet rs = ps.executeQuery();
            int count = 0;
            while (rs.next() && count < 5) {
                double wpm = rs.getDouble("wpm");
                double acc = rs.getDouble("accuracy");
                int mis = rs.getInt("mistakes");
                String ts = rs.getString("timestamp");
                String entry = String.format("WPM: %.2f | Accuracy: %.2f%% | Mistakes: %d | %s", wpm, acc, mis, ts);
                Label entryLabel = new Label(entry);
                entryLabel.setFont(Font.font("Verdana", 14));
                entryLabel.setTextFill(isDarkTheme ? Color.LIGHTGRAY : Color.DARKSLATEGRAY);
                scoreboard.getChildren().add(entryLabel);
                count++;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void toggleTheme() {
        if (isDarkTheme) {
            applyLightTheme();
        } else {
            applyDarkTheme();
        }
        isDarkTheme = !isDarkTheme;
        updateScoreboard();
    }

    private void applyDarkTheme() {
        layout.setStyle("-fx-background-color: #121212;");
        sentenceArea.setStyle("-fx-control-inner-background: #2b2b2b; -fx-text-fill: #ffffff;");
        inputArea.setStyle("-fx-control-inner-background: #1e1e1e; -fx-text-fill: #00ffcc;");
        startButton.setStyle("-fx-background-color: #800080; -fx-text-fill: white;");
        themeToggleButton.setStyle("-fx-background-color: #800080; -fx-text-fill: white;");
        setLabelColors(Color.LIGHTGRAY);
    }

    private void applyLightTheme() {
        layout.setStyle("-fx-background-color: #f4f4f4;");
        sentenceArea.setStyle("-fx-control-inner-background: #ffffff; -fx-text-fill: #000000;");
        inputArea.setStyle("-fx-control-inner-background: #ffffff; -fx-text-fill: #000000;");
        startButton.setStyle("-fx-background-color: #800080; -fx-text-fill: white;");
        themeToggleButton.setStyle("-fx-background-color: #800080; -fx-text-fill: white;");
        setLabelColors(Color.DARKSLATEGRAY);
    }

    private void setLabelColors(Color color) {
        wpmLabel.setTextFill(color);
        accuracyLabel.setTextFill(color);
        charCountLabel.setTextFill(color);
        mistakeLabel.setTextFill(color);
        timeLabel.setTextFill(color);
    }

    public static void main(String[] args) {
        launch(args);
    }
}