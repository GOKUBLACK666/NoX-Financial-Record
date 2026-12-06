package com.nox.financialrecord;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class MainActivity extends Activity {

    private DatabaseHelper database;
    private SecurityManager security;

    private TextView tvCurrentBalance, tvMyBalance;
    private Button btnToggleBalance;

    private boolean currentUnlocked = false;
    private boolean currentBalanceVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        database = new DatabaseHelper(this);
        security = new SecurityManager(this);

        tvCurrentBalance = findViewById(R.id.tvCurrentBalance);
        tvMyBalance = findViewById(R.id.tvMyBalance);
        btnToggleBalance = findViewById(R.id.btnToggleBalance);

        btnToggleBalance.setOnClickListener(v ->
                requireCurrentAccess(() -> {
                    currentBalanceVisible = !currentBalanceVisible;
                    refreshBalances();
                }));

        findViewById(R.id.btnAdd).setOnClickListener(v ->
                requireCurrentAccess(() ->
                        transactionDialog(true, DatabaseHelper.WALLET_CURRENT)));

        findViewById(R.id.btnSpend).setOnClickListener(v ->
                requireCurrentAccess(() ->
                        transactionDialog(false, DatabaseHelper.WALLET_CURRENT)));

        findViewById(R.id.btnMyAdd).setOnClickListener(v ->
                transactionDialog(true, DatabaseHelper.WALLET_MY));

        findViewById(R.id.btnMySpend).setOnClickListener(v ->
                transactionDialog(false, DatabaseHelper.WALLET_MY));

        findViewById(R.id.btnHistory).setOnClickListener(v ->
                requireCurrentAccess(() ->
                        toast("Current History next step mein banegi.")));

        findViewById(R.id.btnMyHistory).setOnClickListener(v ->
                toast("My History next step mein banegi."));

        findViewById(R.id.btnTransfer).setOnClickListener(v ->
                requireCurrentAccess(this::transferDialog));

        refreshBalances();
        checkSecurity();
    }

    private void checkSecurity() {
        if (!security.isPinSet()) {
            setupCredentialsDialog();
        } else {
            unlockDialog();
        }
    }

    private void setupCredentialsDialog() {
        LinearLayout layout = dialogLayout();

        EditText pin = addField(layout, "Choose PIN (4–8 digits)");
        EditText recovery = addField(layout, "Choose Recovery PIN (4–8 digits)");

        pin.setInputType(InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_VARIATION_PASSWORD);

        recovery.setInputType(InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_VARIATION_PASSWORD);

        new AlertDialog.Builder(this)
                .setTitle("NoX Security Setup")
                .setMessage("Current Balance ke liye apna PIN aur alag Recovery PIN banao.")
                .setView(layout)
                .setCancelable(false)
                .setPositiveButton("SAVE", (d, w) -> {
                    boolean saved = security.setupCredentials(
                            pin.getText().toString(),
                            recovery.getText().toString()
                    );

                    if (saved) {
                        currentUnlocked = true;
                        currentBalanceVisible = false;
                        refreshBalances();
                        toast("Security setup successful!");
                    } else {
                        toast("Invalid PIN. Dono alag 4–8 digit ke hone chahiye.");
                        setupCredentialsDialog();
                    }
                })
                .show();
    }

    private void unlockDialog() {
        EditText pin = new EditText(this);
        pin.setHint("Enter Current Balance PIN");
        pin.setInputType(InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_VARIATION_PASSWORD);

        new AlertDialog.Builder(this)
                .setTitle("Current Balance Locked")
                .setView(pin)
                .setCancelable(false)
                .setPositiveButton("UNLOCK", (d, w) -> {
                    if (security.verifyPin(pin.getText().toString())) {
                        currentUnlocked = true;
                        currentBalanceVisible = false;
                        refreshBalances();
                        toast("Current Balance unlocked.");
                    } else {
                        toast("Wrong PIN.");
                        unlockDialog();
                    }
                })
                .setNegativeButton("EXIT", (d, w) -> finish())
                .show();
    }

    private void requireCurrentAccess(Runnable action) {
        if (currentUnlocked) {
            action.run();
        } else {
            unlockDialog();
        }
    }

    private void transactionDialog(boolean isAdd, String wallet) {
        LinearLayout layout = dialogLayout();

        EditText amount = addField(layout, "Amount (₹)");
        EditText description = addField(layout,
                isAdd ? "Money kahan se aaya?" : "Money kahan gaya?");

        amount.setInputType(InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_FLAG_DECIMAL);

        new AlertDialog.Builder(this)
                .setTitle(isAdd ? "ADD MONEY" : "SPEND MONEY")
                .setView(layout)
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("SAVE", (d, w) -> {
                    try {
                        long paise = new BigDecimal(
                                amount.getText().toString().trim())
                                .setScale(2, RoundingMode.UNNECESSARY)
                                .movePointRight(2)
                                .longValueExact();

                        String note = description.getText().toString().trim();

                        if (paise <= 0 || note.isEmpty()) {
                            toast("Amount aur description required hain.");
                            return;
                        }

                        if (!isAdd &&
                                database.getBalancePaise(wallet) < paise) {
                            toast("Insufficient balance.");
                            return;
                        }

                        database.insertTransaction(
                                isAdd ? "ADD" : "SPEND",
                                paise,
                                note,
                                System.currentTimeMillis(),
                                wallet
                        );

                        refreshBalances();
                        toast("Transaction saved!");

                    } catch (Exception e) {
                        toast("Valid amount enter karo. Example: 250.50");
                    }
                })
                .show();
    }

    private void transferDialog() {
        EditText amount = new EditText(this);
        amount.setHint("Transfer amount (₹)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER |
                InputType.TYPE_NUMBER_FLAG_DECIMAL);

        new AlertDialog.Builder(this)
                .setTitle("Self Transfer")
                .setMessage("Current Balance se My Balance mein transfer.")
                .setView(amount)
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("TRANSFER", (d, w) -> {
                    try {
                        long paise = new BigDecimal(
                                amount.getText().toString().trim())
                                .setScale(2, RoundingMode.UNNECESSARY)
                                .movePointRight(2)
                                .longValueExact();

                        if (paise <= 0) {
                            toast("Valid amount enter karo.");
                            return;
                        }

                        boolean success = database.transferToMyBalance(
                                paise, System.currentTimeMillis());

                        refreshBalances();

                        toast(success ? "Transfer successful!" :
                                "Insufficient Current Balance.");

                    } catch (Exception e) {
                        toast("Valid amount enter karo.");
                    }
                })
                .show();
    }

    private void refreshBalances() {

        if (tvMyBalance != null) {
            tvMyBalance.setText(formatMoney(
                    database.getBalancePaise(DatabaseHelper.WALLET_MY)));
        }

        if (tvCurrentBalance != null) {
            tvCurrentBalance.setText(
                    currentUnlocked && currentBalanceVisible
                            ? formatMoney(database.getBalancePaise(
                                    DatabaseHelper.WALLET_CURRENT))
                            : "••••••"
            );
        }

        if (btnToggleBalance != null) {
            btnToggleBalance.setText(
                    currentBalanceVisible ? "🙈" : "👁️"
            );
        }
    }

    private String formatMoney(long paise) {
        return "₹" + BigDecimal.valueOf(paise, 2).toPlainString();
    }

    private LinearLayout dialogLayout() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        int padding = (int) (20 *
                getResources().getDisplayMetrics().density);

        layout.setPadding(padding, padding, padding, padding);

        return layout;
    }

    private EditText addField(LinearLayout layout, String hint) {
        EditText field = new EditText(this);
        field.setHint(hint);
        layout.addView(field);
        return field;
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onStop() {
        super.onStop();

        currentUnlocked = false;
        currentBalanceVisible = false;

        if (tvCurrentBalance != null) {
            tvCurrentBalance.setText("••••••");
        }

        if (btnToggleBalance != null) {
            btnToggleBalance.setText("👁️");
        }
    }
    }
