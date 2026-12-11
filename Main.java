import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.*;

// ============================================================================
// UNIT 3: Custom Exception Definition
// ============================================================================
class InsufficientBalanceException extends Exception {
    public InsufficientBalanceException(String msg) {
        super(msg); // [UNIT 2] super keyword calling parent Exception constructor
    }
}

// ============================================================================
// UNIT 1: Java Fundamentals (Classes, Encapsulation, Constructors, Getters/Setters)
// ============================================================================
class Account {
    // [UNIT 1] Encapsulation: Private member variables
    private int accountNumber;
    private String accountHolderName;
    private double balance;

    // [UNIT 1] Parameterized Constructor
    public Account(int accountNumber, String accountHolderName, double balance) {
        this.accountNumber = accountNumber;
        this.accountHolderName = accountHolderName;
        this.balance = balance;
    }

    public int getAccountNumber() { return accountNumber; }
    public String getAccountHolderName() { return accountHolderName; }
    public double getBalance() { return balance; } // Balance enquiry
    public void setBalance(double balance) { this.balance = balance; }

    // [UNIT 1 & 3] Deposit method with validation, throws and throw
    public void deposit(double amount) throws IllegalArgumentException {
        if (amount <= 0) throw new IllegalArgumentException("Deposit amount must be positive.");
        balance += amount;
    }

    // [UNIT 1 & 3] Standard withdrawal method declaring custom exception
    public void withdraw(double amount) throws InsufficientBalanceException, IllegalArgumentException {
        if (amount <= 0) throw new IllegalArgumentException("Withdrawal amount must be positive.");
        if (amount > balance) throw new InsufficientBalanceException("Insufficient funds! Balance: Rs. " + balance);
        balance -= amount;
    }
}

// ============================================================================
// UNIT 2: Inheritance, Polymorphism & Method Overriding
// ============================================================================
// [UNIT 2] Inheritance: SavingsAccount extends Account
class SavingsAccount extends Account {
    private static final double MIN_BALANCE = 500.0;

    public SavingsAccount(int accountNumber, String accountHolderName, double balance) {
        super(accountNumber, accountHolderName, balance); // [UNIT 2] super constructor
    }

    // [UNIT 2] Method Overriding: Specialized withdrawal enforcing minimum balance
    @Override
    public void withdraw(double amount) throws InsufficientBalanceException, IllegalArgumentException {
        if (getBalance() - amount < MIN_BALANCE) {
            throw new InsufficientBalanceException("Must maintain minimum balance of Rs. " + MIN_BALANCE);
        }
        super.withdraw(amount); // [UNIT 2] super method invocation
    }
}

// ============================================================================
// UNIT 3 & 5: Multithreading & JDBC Transaction Processing
// ============================================================================
// [UNIT 3] Multithreading: Runnable executes database operations asynchronously
class TransactionProcessor implements Runnable {
    private Account account;
    private String type;
    private double amount;
    private JTextArea display;
    private Connection conn;

    public TransactionProcessor(Account account, String type, double amount, JTextArea display, Connection conn) {
        this.account = account;
        this.type = type;
        this.amount = amount;
        this.display = display;
        this.conn = conn;
    }

    @Override
    public void run() {
        try {
            Thread.sleep(250); // Simulate processing latency
            if ("DEPOSIT".equals(type)) account.deposit(amount);
            else if ("WITHDRAW".equals(type)) account.withdraw(amount);

            // [UNIT 5] Update balance using PreparedStatement
            try (PreparedStatement pstmt = conn.prepareStatement("UPDATE accounts SET balance = ? WHERE account_no = ?")) {
                pstmt.setDouble(1, account.getBalance());
                pstmt.setInt(2, account.getAccountNumber());
                pstmt.executeUpdate();
            }

            // [UNIT 5] Log transaction record into SQLite
            try (PreparedStatement pstmt = conn.prepareStatement("INSERT INTO transactions (account_no, type, amount) VALUES (?, ?, ?)")) {
                pstmt.setInt(1, account.getAccountNumber());
                pstmt.setString(2, type);
                pstmt.setDouble(3, amount);
                pstmt.executeUpdate();
            }

            // [UNIT 4] Safe GUI update on Event Dispatch Thread
            SwingUtilities.invokeLater(() ->
                display.append("✔ SUCCESS: " + type + " of Rs. " + amount + " done. Current Balance: Rs. " + account.getBalance() + "\n")
            );
        } catch (InsufficientBalanceException | IllegalArgumentException ex) {
            SwingUtilities.invokeLater(() -> display.append("✖ FAILED: " + ex.getMessage() + "\n"));
        } catch (SQLException ex) {
            SwingUtilities.invokeLater(() -> display.append("DATABASE ERROR: " + ex.getMessage() + "\n"));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}

// ============================================================================
// UNIT 4 & 5: Java Swing GUI, Event Handling & SQLite Database Operations
// ============================================================================
public class Main extends JFrame implements ActionListener {
    // [UNIT 1 & 2] Runtime Polymorphism: Account reference holding SavingsAccount
    private Account currentAccount = null;
    private Connection conn;

    // [UNIT 4] Swing Components
    private JTextField txtAccNo = new JTextField(6), txtName = new JTextField(8), txtAmount = new JTextField(8);
    private JButton btnCreate = new JButton("Create A/C"), btnLogin = new JButton("Login"), btnLogout = new JButton("Logout");
    private JButton btnDeposit = new JButton("Deposit"), btnWithdraw = new JButton("Withdraw"), btnBalance = new JButton("Check Balance"), btnHistory = new JButton("Transaction History");
    private JTextArea txtDisplay = new JTextArea();
    private JLabel lblStatus = new JLabel("Status: Please Login or Create an Account", JLabel.CENTER);

    public Main() {
        initDatabase(); // [UNIT 5] Auto-create tables & connection
        setTitle("Simple Banking Management System (Units 1-5)");
        setSize(600, 520);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        // Top Panel: Authentication & Status
        JPanel topPanel = new JPanel(new GridLayout(3, 1, 3, 3));
        lblStatus.setFont(new Font("Arial", Font.BOLD, 13));
        lblStatus.setForeground(Color.BLUE);
        JPanel authInputs = new JPanel();
        authInputs.add(new JLabel("A/C No:")); authInputs.add(txtAccNo);
        authInputs.add(new JLabel("Name:"));   authInputs.add(txtName);
        JPanel authBtns = new JPanel();
        authBtns.add(btnCreate); authBtns.add(btnLogin); authBtns.add(btnLogout);
        btnLogout.setEnabled(false);
        btnCreate.addActionListener(this); btnLogin.addActionListener(this); btnLogout.addActionListener(this);
        topPanel.add(lblStatus); topPanel.add(authInputs); topPanel.add(authBtns);
        add(topPanel, BorderLayout.NORTH);

        // Center: Output display
        txtDisplay.setEditable(false);
        txtDisplay.setFont(new Font("Monospaced", Font.PLAIN, 12));
        add(new JScrollPane(txtDisplay), BorderLayout.CENTER);

        // Bottom Panel: Banking Operations
        JPanel bottomPanel = new JPanel(new GridLayout(2, 1, 3, 3));
        JPanel amtPanel = new JPanel();
        amtPanel.add(new JLabel("Enter Amount (Rs.):")); amtPanel.add(txtAmount);
        JPanel opsBtns = new JPanel();
        opsBtns.add(btnDeposit); opsBtns.add(btnWithdraw); opsBtns.add(btnBalance); opsBtns.add(btnHistory);
        btnDeposit.addActionListener(this); btnWithdraw.addActionListener(this);
        btnBalance.addActionListener(this); btnHistory.addActionListener(this);
        bottomPanel.add(amtPanel); bottomPanel.add(opsBtns);
        add(bottomPanel, BorderLayout.SOUTH);

        setOpsEnabled(false);
        txtDisplay.append("Welcome! Connected to SQLite database 'bank.db'.\nQuick Start: Enter A/C No & Name to 'Create A/C', or enter A/C No and click 'Login'.\n\n");
    }

    private void setOpsEnabled(boolean enabled) {
        btnDeposit.setEnabled(enabled); btnWithdraw.setEnabled(enabled);
        btnBalance.setEnabled(enabled); btnHistory.setEnabled(enabled);
        btnLogout.setEnabled(enabled);  btnLogin.setEnabled(!enabled); btnCreate.setEnabled(!enabled);
    }

    // [UNIT 5] Database connection & table setup
    private void initDatabase() {
        try {
            conn = DriverManager.getConnection("jdbc:sqlite:bank.db");
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("CREATE TABLE IF NOT EXISTS accounts (account_no INTEGER PRIMARY KEY, name TEXT, balance REAL)");
                stmt.execute("CREATE TABLE IF NOT EXISTS transactions (id INTEGER PRIMARY KEY AUTOINCREMENT, account_no INTEGER, type TEXT, amount REAL, timestamp DATETIME DEFAULT CURRENT_TIMESTAMP)");
            }
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this, "Database Connection Error: " + e.getMessage());
        }
    }

    // [UNIT 4] Event Handling
    @Override
    public void actionPerformed(ActionEvent e) {
        try {
            if (e.getSource() == btnCreate) { // 1. Create Account
                int accNo = Integer.parseInt(txtAccNo.getText().trim());
                String name = txtName.getText().trim();
                if (name.isEmpty()) { JOptionPane.showMessageDialog(this, "Enter account holder name!"); return; }
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO accounts VALUES (?, ?, ?)")) {
                    ps.setInt(1, accNo); ps.setString(2, name); ps.setDouble(3, 1000.0);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("INSERT INTO transactions (account_no, type, amount) VALUES (?, ?, ?)")) {
                    ps.setInt(1, accNo); ps.setString(2, "CREATED"); ps.setDouble(3, 1000.0);
                    ps.executeUpdate();
                }
                txtDisplay.append("✔ Account #" + accNo + " created for " + name + " (Initial Balance: Rs. 1000). Please Login.\n");
                return;
            }
            if (e.getSource() == btnLogin) { // 2. Login
                int accNo = Integer.parseInt(txtAccNo.getText().trim());
                try (PreparedStatement ps = conn.prepareStatement("SELECT name, balance FROM accounts WHERE account_no = ?")) {
                    ps.setInt(1, accNo);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            // [UNIT 1 & 2] Runtime Polymorphism
                            currentAccount = new SavingsAccount(accNo, rs.getString("name"), rs.getDouble("balance"));
                            lblStatus.setText("Logged in: A/C " + accNo + " - " + currentAccount.getAccountHolderName() + " (Savings)");
                            setOpsEnabled(true);
                            txtDisplay.append("✔ Logged in as " + currentAccount.getAccountHolderName() + ". Balance: Rs. " + currentAccount.getBalance() + "\n");
                        } else JOptionPane.showMessageDialog(this, "Account not found! Create account first.");
                    }
                }
                return;
            }
            if (e.getSource() == btnLogout) { // 3. Logout
                currentAccount = null;
                lblStatus.setText("Status: Logged out. Please Login or Create an Account");
                setOpsEnabled(false);
                txtDisplay.append("ℹ Logged out.\n");
                return;
            }
            if (e.getSource() == btnBalance) { // 4. Balance Enquiry
                txtDisplay.append("ℹ Balance Enquiry: Current balance is Rs. " + currentAccount.getBalance() + "\n");
                return;
            }
            if (e.getSource() == btnHistory) { // 5. Transaction History
                txtDisplay.append("\n--- TRANSACTION HISTORY FOR A/C " + currentAccount.getAccountNumber() + " ---\n");
                try (PreparedStatement ps = conn.prepareStatement("SELECT type, amount, timestamp FROM transactions WHERE account_no = ? ORDER BY id DESC")) {
                    ps.setInt(1, currentAccount.getAccountNumber());
                    try (ResultSet rs = ps.executeQuery()) {
                        boolean found = false;
                        while (rs.next()) {
                            found = true;
                            txtDisplay.append(String.format("[%s] %s: Rs. %.2f\n", rs.getString("timestamp"), rs.getString("type"), rs.getDouble("amount")));
                        }
                        if (!found) txtDisplay.append("No transaction records found.\n");
                    }
                }
                txtDisplay.append("--------------------------------------------------\n");
                return;
            }
            // 6. Deposit & Withdraw
            double amount = Double.parseDouble(txtAmount.getText().trim());
            if (e.getSource() == btnDeposit) {
                new Thread(new TransactionProcessor(currentAccount, "DEPOSIT", amount, txtDisplay, conn)).start(); // [UNIT 3]
            } else if (e.getSource() == btnWithdraw) {
                new Thread(new TransactionProcessor(currentAccount, "WITHDRAW", amount, txtDisplay, conn)).start();
            }
            txtAmount.setText("");
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Enter valid numbers for A/C No and Amount!", "Input Error", JOptionPane.ERROR_MESSAGE);
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(this, "Database Error: " + ex.getMessage(), "DB Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new Main().setVisible(true));
    }
}