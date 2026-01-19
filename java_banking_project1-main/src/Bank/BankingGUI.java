package Bank;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;

public class BankingGUI extends JFrame {
    private BankingService service;
    private DefaultTableModel customerModel = new DefaultTableModel(new Object[]{"Customer ID", "Name", "Address", "Contact"}, 0);
    private JTable table;

    public BankingGUI() {
        service = new BankingServiceImpl();
        setTitle("Banking System GUI");
        setSize(800, 600);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Banking Management System", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 24));
        panel.add(title, BorderLayout.NORTH);

        // Table section
        table = new JTable(customerModel);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);

        // Input section
        JPanel formPanel = new JPanel(new GridLayout(5, 2, 8, 8));
        JTextField idField = new JTextField();
        JTextField nameField = new JTextField();
        JTextField addressField = new JTextField();
        JTextField contactField = new JTextField();
        JButton addBtn = new JButton("Add Customer");

        formPanel.add(new JLabel("Customer ID:"));
        formPanel.add(idField);
        formPanel.add(new JLabel("Name:"));
        formPanel.add(nameField);
        formPanel.add(new JLabel("Address:"));
        formPanel.add(addressField);
        formPanel.add(new JLabel("Contact:"));
        formPanel.add(contactField);
        formPanel.add(new JLabel());
        formPanel.add(addBtn);

        panel.add(formPanel, BorderLayout.SOUTH);

        addBtn.addActionListener(e -> {
            try {
                int id = Integer.parseInt(idField.getText());
                String name = nameField.getText();
                String address = addressField.getText();
                String contact = contactField.getText();
                Customer c = new Customer(id, name, address, contact);
                service.addCustomer(c);
                refreshTable();
                idField.setText("");
                nameField.setText("");
                addressField.setText("");
                contactField.setText("");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Invalid Input: " + ex.getMessage());
            }
        });

        add(panel);
        refreshTable();
    }

    private void refreshTable() {
        customerModel.setRowCount(0);
        for (Customer c : service.getAllCustomers()) {
            customerModel.addRow(new Object[]{c.getCustomerID(), c.getName(), c.getAddress(), c.getContact()});
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new BankingGUI().setVisible(true));
    }
}
