import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.DecimalFormat;
import java.util.Base64;
import java.util.Random;

public class ATMSystem {
    private static HikariDataSource dataSource;
    private static final int MAX_ATTEMPTS = 3;
    private static final DecimalFormat df = new DecimalFormat("#,##0.00");
    private static int attempts = 0;

    private static JFrame frame;
    private static JPanel cardPanel;
    private static CardLayout cardLayout;

    // Login components
    private static JPasswordField pinField;
    private static JLabel attemptsLabel;

    // Main menu components
    private static JLabel balanceLabel;
    private static String currentAccountNumber;

    // New: Components for Create Account Panel
    private static JPasswordField newAccountPinField;
    private static JPasswordField confirmNewAccountPinField;
    private static JTextField initialDepositField;

    public static void main(String[] args) {
        // Initialize database connection pool using HikariCP
        try {
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl("jdbc:mariadb://localhost:3306/atm_system");
            config.setUsername("root");
            config.setPassword("your_new_password"); // Make sure this is your actual MariaDB root password
            config.setMaximumPoolSize(10);
            config.setConnectionTimeout(30000); // 30 seconds
            config.setIdleTimeout(600000); // 10 minutes
            config.setMaxLifetime(1800000); // 30 minutes

            dataSource = new HikariDataSource(config);

            // Test connection
            try (Connection conn = dataSource.getConnection()) {
                System.out.println("Connected to database successfully");
            }

            SwingUtilities.invokeLater(() -> createAndShowGUI());
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(null,
                    "Failed to connect to database: " + e.getMessage(),
                    "Database Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }

    private static Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public static void closeDataSource() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            System.out.println("HikariCP connection pool closed.");
        }
    }

    private static void createAndShowGUI() {
        frame = new JFrame("ATM System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(400, 350); // Increased size slightly to accommodate new elements
        frame.setLocationRelativeTo(null);

        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);

        // Add new create account panel
        cardPanel.add(createLoginPanel(), "LOGIN");
        cardPanel.add(createCreateAccountPanel(), "CREATE_ACCOUNT"); // NEW PANEL ADDED
        cardPanel.add(createMainMenuPanel(), "MENU");
        cardPanel.add(createDepositPanel(), "DEPOSIT");
        cardPanel.add(createWithdrawPanel(), "WITHDRAW");
        cardPanel.add(createTransferPanel(), "TRANSFER");
        cardPanel.add(createChangePinPanel(), "CHANGE_PIN");

        frame.add(cardPanel);
        frame.setVisible(true);

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent windowEvent) {
                closeDataSource();
            }
        });
    }

    private static JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridLayout(5, 1, 10, 10)); // Changed to 5 rows for new button
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel titleLabel = new JLabel("Welcome to ATM System", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));

        JPanel pinPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        pinPanel.add(new JLabel("Enter PIN: "));
        pinField = new JPasswordField(10);
        pinPanel.add(pinField);

        attemptsLabel = new JLabel("Attempts remaining: " + (MAX_ATTEMPTS - attempts), JLabel.CENTER);
        attemptsLabel.setForeground(Color.RED);

        JButton loginButton = new JButton("Login");
        loginButton.addActionListener(e -> authenticate());

        JButton createAccountButton = new JButton("Create New Account"); // NEW BUTTON
        createAccountButton.addActionListener(e -> {
            pinField.setText(""); // Clear pin field when navigating
            attempts = 0; // Reset attempts for new account creation
            attemptsLabel.setText("Attempts remaining: " + (MAX_ATTEMPTS - attempts)); // Update label
            cardLayout.show(cardPanel, "CREATE_ACCOUNT");
        });

        panel.add(titleLabel);
        panel.add(pinPanel);
        panel.add(attemptsLabel);
        panel.add(loginButton);
        panel.add(createAccountButton); // Add the new button

        return panel;
    }

    // NEW PANEL FOR ACCOUNT CREATION
    private static JPanel createCreateAccountPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel inputPanel = new JPanel(new GridLayout(5, 1, 10, 10)); // 5 rows for labels and fields
        JLabel titleLabel = new JLabel("Create New Account", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));

        JPanel newPinPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        newPinPanel.add(new JLabel("New PIN (min 4 digits): "));
        newAccountPinField = new JPasswordField(10);
        newPinPanel.add(newAccountPinField);

        JPanel confirmPinPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        confirmPinPanel.add(new JLabel("Confirm PIN: "));
        confirmNewAccountPinField = new JPasswordField(10);
        confirmPinPanel.add(confirmNewAccountPinField);

        JPanel depositPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        depositPanel.add(new JLabel("Initial Deposit: $"));
        initialDepositField = new JTextField(10);
        depositPanel.add(initialDepositField);

        inputPanel.add(titleLabel);
        inputPanel.add(newPinPanel);
        inputPanel.add(confirmPinPanel);
        inputPanel.add(depositPanel);
        // An empty label for spacing, or could be used for error messages specific to creation
        inputPanel.add(new JLabel("Minimum deposit: $10.00", JLabel.CENTER));

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton createButton = new JButton("Create Account");
        JButton backToLoginButton = new JButton("Back to Login");

        createButton.addActionListener(e -> createAccount());
        backToLoginButton.addActionListener(e -> {
            // Clear fields when going back
            newAccountPinField.setText("");
            confirmNewAccountPinField.setText("");
            initialDepositField.setText("");
            cardLayout.show(cardPanel, "LOGIN");
        });

        buttonPanel.add(createButton);
        buttonPanel.add(backToLoginButton);

        panel.add(inputPanel, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
    }


    private static JPanel createMainMenuPanel() {
        JPanel panel = new JPanel(new GridLayout(7, 1, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel titleLabel = new JLabel("ATM Main Menu", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));

        balanceLabel = new JLabel("Balance: $" + df.format(getCurrentBalance()), JLabel.CENTER);
        balanceLabel.setFont(new Font("Arial", Font.PLAIN, 16));

        JButton checkBalanceButton = new JButton("1. Check Balance");
        JButton depositButton = new JButton("2. Deposit");
        JButton withdrawButton = new JButton("3. Withdraw");
        JButton transferButton = new JButton("4. Bank Transfer");
        JButton changePinButton = new JButton("5. Change PIN");
        JButton exitButton = new JButton("6. Exit");

        checkBalanceButton.addActionListener(e -> updateBalanceDisplay());
        depositButton.addActionListener(e -> cardLayout.show(cardPanel, "DEPOSIT"));
        withdrawButton.addActionListener(e -> cardLayout.show(cardPanel, "WITHDRAW"));
        transferButton.addActionListener(e -> cardLayout.show(cardPanel, "TRANSFER"));
        changePinButton.addActionListener(e -> cardLayout.show(cardPanel, "CHANGE_PIN"));
        exitButton.addActionListener(e -> {
            closeDataSource(); // Close pool on exit
            System.exit(0);
        });

        panel.add(titleLabel);
        panel.add(balanceLabel);
        panel.add(checkBalanceButton);
        panel.add(depositButton);
        panel.add(withdrawButton);
        panel.add(transferButton);
        panel.add(exitButton);

        return panel;
    }

    private static JPanel createDepositPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel inputPanel = new JPanel(new GridLayout(3, 1, 10, 10));
        JLabel titleLabel = new JLabel("Deposit Funds", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));

        JPanel amountPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        amountPanel.add(new JLabel("Amount: $"));
        JTextField amountField = new JTextField(10);
        amountPanel.add(amountField);

        inputPanel.add(titleLabel);
        inputPanel.add(amountPanel);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton depositButton = new JButton("Deposit");
        JButton backButton = new JButton("Back to Menu");

        depositButton.addActionListener(e -> {
            try {
                double amount = Double.parseDouble(amountField.getText());
                if (amount <= 0) {
                    JOptionPane.showMessageDialog(frame, "Amount must be positive.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (deposit(amount)) {
                    updateBalanceDisplay();
                    JOptionPane.showMessageDialog(frame, "Deposit successful!", "Success", JOptionPane.INFORMATION_MESSAGE);
                    amountField.setText("");
                    cardLayout.show(cardPanel, "MENU");
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame, "Invalid amount. Please enter numbers only.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        backButton.addActionListener(e -> {
            amountField.setText("");
            cardLayout.show(cardPanel, "MENU");
        });

        buttonPanel.add(depositButton);
        buttonPanel.add(backButton);

        panel.add(inputPanel, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
    }

    private static JPanel createWithdrawPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel inputPanel = new JPanel(new GridLayout(3, 1, 10, 10));
        JLabel titleLabel = new JLabel("Withdraw Funds", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));

        JPanel amountPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        amountPanel.add(new JLabel("Amount: $"));
        JTextField amountField = new JTextField(10);
        amountPanel.add(amountField);

        inputPanel.add(titleLabel);
        inputPanel.add(amountPanel);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton withdrawButton = new JButton("Withdraw");
        JButton backButton = new JButton("Back to Menu");

        withdrawButton.addActionListener(e -> {
            try {
                double amount = Double.parseDouble(amountField.getText());
                if (amount <= 0) {
                    JOptionPane.showMessageDialog(frame, "Amount must be positive.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (withdraw(amount)) {
                    updateBalanceDisplay();
                    JOptionPane.showMessageDialog(frame, "Withdrawal successful!", "Success", JOptionPane.INFORMATION_MESSAGE);
                    amountField.setText("");
                    cardLayout.show(cardPanel, "MENU");
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame, "Invalid amount. Please enter numbers only.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        backButton.addActionListener(e -> {
            amountField.setText("");
            cardLayout.show(cardPanel, "MENU");
        });

        buttonPanel.add(withdrawButton);
        buttonPanel.add(backButton);

        panel.add(inputPanel, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
    }

    private static JPanel createTransferPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel inputPanel = new JPanel(new GridLayout(5, 1, 10, 10));
        JLabel titleLabel = new JLabel("Bank Transfer", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));

        JPanel bankPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        bankPanel.add(new JLabel("Bank Name: "));
        JTextField bankField = new JTextField(15);
        bankPanel.add(bankField);

        JPanel accountPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        accountPanel.add(new JLabel("Account Number: "));
        JTextField accountField = new JTextField(15);
        accountPanel.add(accountField);

        JPanel amountPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        amountPanel.add(new JLabel("Amount: $"));
        JTextField amountField = new JTextField(10);
        amountPanel.add(amountField);

        inputPanel.add(titleLabel);
        inputPanel.add(bankPanel);
        inputPanel.add(accountPanel);
        inputPanel.add(amountPanel);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton transferButton = new JButton("Transfer");
        JButton backButton = new JButton("Back to Menu");

        transferButton.addActionListener(e -> {
            try {
                String bankName = bankField.getText();
                String accountNumber = accountField.getText();
                double amount = Double.parseDouble(amountField.getText());

                if (bankName.isEmpty() || accountNumber.isEmpty()) {
                    JOptionPane.showMessageDialog(frame, "Please fill all fields.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (amount <= 0) {
                    JOptionPane.showMessageDialog(frame, "Amount must be positive.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (transfer(bankName, accountNumber, amount)) {
                    updateBalanceDisplay();
                    String message = String.format("Transfer successful!\n\nAmount: $%s\nBank: %s\nAccount: %s",
                            df.format(amount), bankName, accountNumber);
                    JOptionPane.showMessageDialog(frame, message, "Transfer Complete", JOptionPane.INFORMATION_MESSAGE);
                    bankField.setText("");
                    accountField.setText("");
                    amountField.setText("");
                    cardLayout.show(cardPanel, "MENU");
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame, "Invalid amount. Please enter numbers only.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        });

        backButton.addActionListener(e -> {
            bankField.setText("");
            accountField.setText("");
            amountField.setText("");
            cardLayout.show(cardPanel, "MENU");
        });

        buttonPanel.add(transferButton);
        buttonPanel.add(backButton);

        panel.add(inputPanel, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
    }

    private static JPanel createChangePinPanel() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel inputPanel = new JPanel(new GridLayout(4, 1, 10, 10));
        JLabel titleLabel = new JLabel("Change PIN", JLabel.CENTER);
        titleLabel.setFont(new Font("Arial", Font.BOLD, 18));

        JPanel currentPinPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        currentPinPanel.add(new JLabel("Current PIN: "));
        JPasswordField currentPinField = new JPasswordField(10);
        currentPinPanel.add(currentPinField);

        JPanel newPinPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        newPinPanel.add(new JLabel("New PIN: "));
        JPasswordField newPinField = new JPasswordField(10);
        newPinPanel.add(newPinField);

        JPanel confirmPinPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        confirmPinPanel.add(new JLabel("Confirm PIN: "));
        JPasswordField confirmPinField = new JPasswordField(10);
        confirmPinPanel.add(confirmPinField);

        inputPanel.add(titleLabel);
        inputPanel.add(currentPinPanel);
        inputPanel.add(newPinPanel);
        inputPanel.add(confirmPinPanel);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        JButton changeButton = new JButton("Change PIN");
        JButton backButton = new JButton("Back to Menu");

        changeButton.addActionListener(e -> {
            String currentPin = new String(currentPinField.getPassword());
            String newPin = new String(newPinField.getPassword());
            String confirmPin = new String(confirmPinField.getPassword());

            if (!verifyPin(currentPin, getStoredPinHash())) {
                JOptionPane.showMessageDialog(frame, "Incorrect current PIN.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (newPin.length() < 4) {
                JOptionPane.showMessageDialog(frame, "PIN must be at least 4 characters.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (!newPin.equals(confirmPin)) {
                JOptionPane.showMessageDialog(frame, "New PINs do not match.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (changePin(newPin)) {
                JOptionPane.showMessageDialog(frame, "PIN changed successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
                currentPinField.setText("");
                newPinField.setText("");
                confirmPinField.setText("");
                cardLayout.show(cardPanel, "MENU");
            }
        });

        backButton.addActionListener(e -> {
            currentPinField.setText("");
            newPinField.setText("");
            confirmPinField.setText("");
            cardLayout.show(cardPanel, "MENU");
        });

        buttonPanel.add(changeButton);
        buttonPanel.add(backButton);

        panel.add(inputPanel, BorderLayout.CENTER);
        panel.add(buttonPanel, BorderLayout.SOUTH);

        return panel;
    }

    // Database operations

    // NEW METHOD: Handle account creation
    private static void createAccount() {
        String newPin = new String(newAccountPinField.getPassword());
        String confirmPin = new String(confirmNewAccountPinField.getPassword());
        String initialDepositText = initialDepositField.getText();

        if (newPin.isEmpty() || confirmPin.isEmpty() || initialDepositText.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "All fields are required.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (newPin.length() < 4) {
            JOptionPane.showMessageDialog(frame, "PIN must be at least 4 characters.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (!newPin.equals(confirmPin)) {
            JOptionPane.showMessageDialog(frame, "New PINs do not match.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        double initialDeposit;
        try {
            initialDeposit = Double.parseDouble(initialDepositText);
            if (initialDeposit < 10.00) { // Minimum deposit of KES 10.00 or USD 10.00 (adjust as needed for your currency)
                JOptionPane.showMessageDialog(frame, "Initial deposit must be at least $10.00.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(frame, "Invalid deposit amount. Please enter numbers only.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Generate a unique account number
        String newAccountNumber = generateUniqueAccountNumber();
        if (newAccountNumber == null) {
            JOptionPane.showMessageDialog(frame, "Failed to generate a unique account number. Please try again.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false); // Start transaction

            try {
                // Hash the new PIN
                String hashedPin = hashPin(newPin);

                // Insert into accounts table
                try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO accounts (account_number, pin, balance) VALUES (?, ?, ?)")) {
                    stmt.setString(1, newAccountNumber);
                    stmt.setString(2, hashedPin);
                    stmt.setDouble(3, initialDeposit);
                    stmt.executeUpdate();
                }

                // Record initial deposit as a transaction
                try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO transactions (account_number, amount, type, description) VALUES (?, ?, 'DEPOSIT', 'Initial Account Deposit')")) {
                    stmt.setString(1, newAccountNumber);
                    stmt.setDouble(2, initialDeposit);
                    stmt.executeUpdate();
                }

                conn.commit(); // Commit transaction
                JOptionPane.showMessageDialog(frame,
                        "Account created successfully!\nYour Account Number: " + newAccountNumber,
                        "Account Created", JOptionPane.INFORMATION_MESSAGE);

                // Clear fields and go back to login
                newAccountPinField.setText("");
                confirmNewAccountPinField.setText("");
                initialDepositField.setText("");
                cardLayout.show(cardPanel, "LOGIN");

            } catch (SQLException ex) {
                conn.rollback(); // Rollback on error
                JOptionPane.showMessageDialog(frame,
                        "Failed to create account: " + ex.getMessage(),
                        "Database Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(frame,
                    "Database connection error: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        } catch (NoSuchAlgorithmException e) {
            JOptionPane.showMessageDialog(frame,
                    "PIN hashing algorithm not found: " + e.getMessage(),
                    "Security Error", JOptionPane.ERROR_MESSAGE);
        }
    }


    // NEW METHOD: Generate a unique account number
    private static String generateUniqueAccountNumber() {
        Random random = new Random();
        String accountNumber = "";
        boolean unique = false;
        int maxAttempts = 5; // Prevent infinite loops in case of extreme collisions
        int attempts = 0;

        while (!unique && attempts < maxAttempts) {
            // Generate a 10-digit number. Adjust length as needed.
            long num = 1000000000L + (long)(random.nextDouble() * 9000000000L); // Ensures 10 digits
            accountNumber = String.valueOf(num);

            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "SELECT COUNT(*) FROM accounts WHERE account_number = ?")) {
                stmt.setString(1, accountNumber);
                ResultSet rs = stmt.executeQuery();
                if (rs.next() && rs.getInt(1) == 0) {
                    unique = true;
                }
            } catch (SQLException e) {
                e.printStackTrace(); // Log the error, but try again
                return null; // Critical error, can't guarantee uniqueness
            }
            attempts++;
        }
        return unique ? accountNumber : null; // Return null if unable to generate unique number
    }


    // NEW METHOD: Centralized PIN hashing (replaces direct use in changePin and createAccount)
    private static String hashPin(String plainPin) throws NoSuchAlgorithmException {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] hash = md.digest(plainPin.getBytes());
        return Base64.getEncoder().encodeToString(hash);
    }


    private static void authenticate() {
        String enteredPin = new String(pinField.getPassword());

        try (Connection conn = getConnection();
             // IMPORTANT: The hardcoded account number '1234567890' should be replaced
             // if you want users to log in with THEIR generated account numbers.
             // For this example, I'll assume a login by PIN only for simplicity,
             // or you'd need an account number input field on the login screen.
             // If you want to use the generated account numbers, you'd need to add
             // a JTextField for account number input on the login panel.
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT account_number, pin FROM accounts WHERE account_number = ?")) {

            // For now, let's assume we still use a fixed account for login testing
            // or modify the login panel to accept an account number.
            // If you want to test with a generated account, you'd need to either
            // 1. Hardcode a generated account number (not good for real app)
            // 2. Add an input field for account number on the login panel.
            // For now, let's assume a login using the LAST CREATED account for demonstration purposes
            // This is NOT ideal for a real system but simplifies testing for now.
            // A better solution involves an account number input field or a mechanism to select.

            // Let's modify this to simply find an account with the matching PIN,
            // which is a simplification for a real ATM where you'd have an account card/number.
            // For a robust system, you'd need an account number input on the login panel.
            // I'll re-enable the hardcoded account number for initial testing,
            // but strongly advise adding an account number field to the login GUI later.

            // To allow login with *any* account's PIN, we need to iterate through accounts
            // or add an account number input field.
            // For this version, let's assume `currentAccountNumber` is known *after* successful creation
            // or if we're only using a test account.

            // Temporary solution for demonstration: Find an account with the matching PIN.
            // This is insecure for a real system without an account number.
            // In a real ATM, you'd swipe a card or enter an account number *first*.
            // Since we don't have an account number input field on the login,
            // we'll search by PIN, but this is a security flaw in a real system.
            // For learning purposes, we'll proceed this way.

            PreparedStatement findAccountStmt = conn.prepareStatement(
                    "SELECT account_number, pin FROM accounts");
            ResultSet rs = findAccountStmt.executeQuery();

            String foundAccountNumber = null;
            String foundStoredPinHash = null;
            boolean authenticated = false;

            while (rs.next()) {
                foundAccountNumber = rs.getString("account_number");
                foundStoredPinHash = rs.getString("pin");

                if (verifyPin(enteredPin, foundStoredPinHash)) {
                    authenticated = true;
                    currentAccountNumber = foundAccountNumber; // Set the current account number
                    break;
                }
            }
            rs.close(); // Close the first result set

            if (authenticated) {
                attempts = 0;
                pinField.setText("");
                updateBalanceDisplay();
                cardLayout.show(cardPanel, "MENU");
                return;
            }


            // If we get here, authentication failed (no matching account found)
            attempts++;
            attemptsLabel.setText("Attempts remaining: " + (MAX_ATTEMPTS - attempts));
            pinField.setText("");

            if (attempts >= MAX_ATTEMPTS) {
                JOptionPane.showMessageDialog(frame,
                        "Maximum attempts reached. Application locked.",
                        "Error", JOptionPane.ERROR_MESSAGE);
                System.exit(0);
            } else {
                JOptionPane.showMessageDialog(frame,
                        "Incorrect PIN. Please try again.",
                        "Login Failed", JOptionPane.WARNING_MESSAGE);
            }

        } catch (SQLException e) {
            JOptionPane.showMessageDialog(frame,
                    "Database error during authentication: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }


    private static boolean verifyPin(String enteredPin, String storedPinHash) {
        try {
            return hashPin(enteredPin).equals(storedPinHash); // Use the new hashPin method
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return false;
        }
    }

    private static String getStoredPinHash() {
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT pin FROM accounts WHERE account_number = ?")) {

            stmt.setString(1, currentAccountNumber);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getString("pin");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "";
    }

    private static double getCurrentBalance() {
        if (currentAccountNumber == null) return 0.0; // Handle case before login
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT balance FROM accounts WHERE account_number = ?")) {

            stmt.setString(1, currentAccountNumber);
            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {
                return rs.getDouble("balance");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0.0;
    }

    private static void updateBalanceDisplay() {
        balanceLabel.setText("Balance: $" + df.format(getCurrentBalance()));
    }

    private static boolean deposit(double amount) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Update balance
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE accounts SET balance = balance + ? WHERE account_number = ?")) {
                    stmt.setDouble(1, amount);
                    stmt.setString(2, currentAccountNumber);
                    stmt.executeUpdate();
                }

                // Record transaction
                try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO transactions (account_number, amount, type, description) VALUES (?, ?, 'DEPOSIT', 'ATM Deposit')")) {
                    stmt.setString(1, currentAccountNumber);
                    stmt.setDouble(2, amount);
                    stmt.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                JOptionPane.showMessageDialog(frame,
                        "Deposit failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                return false;
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(frame,
                    "Database error during deposit: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private static boolean withdraw(double amount) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Check balance first
                double currentBalance = getCurrentBalance();
                if (amount > currentBalance) {
                    JOptionPane.showMessageDialog(frame,
                            "Insufficient funds.",
                            "Error", JOptionPane.ERROR_MESSAGE);
                    return false;
                }

                // Update balance
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE accounts SET balance = balance - ? WHERE account_number = ?")) {
                    stmt.setDouble(1, amount);
                    stmt.setString(2, currentAccountNumber);
                    stmt.executeUpdate();
                }

                // Record transaction
                try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO transactions (account_number, amount, type, description) VALUES (?, ?, 'WITHDRAWAL', 'ATM Withdrawal')")) {
                    stmt.setString(1, currentAccountNumber);
                    stmt.setDouble(2, amount);
                    stmt.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                JOptionPane.showMessageDialog(frame,
                        "Withdrawal failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                return false;
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(frame,
                    "Database error during withdrawal: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private static boolean transfer(String bankName, String accountNumber, double amount) {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);

            try {
                // Check balance first
                double currentBalance = getCurrentBalance();
                if (amount > currentBalance) {
                    JOptionPane.showMessageDialog(frame,
                            "Insufficient funds.",
                            "Error", JOptionPane.ERROR_MESSAGE);
                    return false;
                }

                // Update balance
                try (PreparedStatement stmt = conn.prepareStatement(
                        "UPDATE accounts SET balance = balance - ? WHERE account_number = ?")) {
                    stmt.setDouble(1, amount);
                    stmt.setString(2, currentAccountNumber);
                    stmt.executeUpdate();
                }

                // Record transaction
                try (PreparedStatement stmt = conn.prepareStatement(
                        "INSERT INTO transactions (account_number, amount, type, description) VALUES (?, ?, 'TRANSFER', ?)")) {
                    stmt.setString(1, currentAccountNumber);
                    stmt.setDouble(2, amount);
                    stmt.setString(3, "Transfer to " + bankName + " account " + accountNumber);
                    stmt.executeUpdate();
                }

                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                JOptionPane.showMessageDialog(frame,
                        "Transfer failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
                return false;
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(frame,
                    "Database error during transfer: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }

    private static boolean changePin(String newPin) {
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE accounts SET pin = ? WHERE account_number = ?")) {

            // Hash the new PIN using the centralized method
            String newPinHash = hashPin(newPin);

            stmt.setString(1, newPinHash);
            stmt.setString(2, currentAccountNumber);
            int rowsUpdated = stmt.executeUpdate();

            return rowsUpdated > 0;
        } catch (SQLException | NoSuchAlgorithmException e) {
            JOptionPane.showMessageDialog(frame,
                    "Failed to change PIN: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }
}