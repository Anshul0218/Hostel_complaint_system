// Name=Anshul Gaur
// Roll No: 24BCON0388
// Section:B
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.*;

interface Trackable {
    String getSummary();
    void escalatePriority();
}

class InvalidComplaintException extends Exception {
    public InvalidComplaintException(String message) {
        super(message);
    }
}


abstract class MaintenanceTicket implements Serializable, Trackable {
    private static final long serialVersionUID = 1L;

    protected String ticketId, studentName, hostelBlock, status;
    protected Integer roomNumber; // Wrapper class

    public MaintenanceTicket(String ticketId, String studentName, String hostelBlock, Integer roomNumber) {
        this.ticketId = ticketId;
        this.studentName = studentName;
        this.hostelBlock = hostelBlock;
        this.roomNumber = roomNumber;
        this.status = "OPEN";
    }

    public abstract String getCategory();
    public abstract String getPriority();

    public String getTicketId() { return ticketId; }
    public void setStatus(String status) { this.status = status; }
}


class HostelComplaint extends MaintenanceTicket {
    private static final long serialVersionUID = 2L;
    private String category, priority, description;

    public HostelComplaint(String ticketId, String studentName, String hostelBlock,
                           Integer roomNumber, String category, String priority, String description) {
        super(ticketId, studentName, hostelBlock, roomNumber);
        this.category = category;
        this.priority = priority;
        this.description = description;
    }

    @Override public String getCategory() { return category; }
    @Override public String getPriority() { return priority; }

    public Object[] toTableRow() {
        return new Object[]{ticketId, studentName, hostelBlock, roomNumber, category, priority, status, description};
    }

    @Override
    public void escalatePriority() {
        switch (priority) {
            case "Low":    priority = "Medium"; break;
            case "Medium": priority = "High"; break;
            case "High":   priority = "CRITICAL"; break;
        }
    }

    @Override
    public String getSummary() {
        return ticketId + " | " + studentName + " | " + hostelBlock + " Room " + roomNumber +
               " | " + category + " [" + priority + "] | Status: " + status + " | Issue: " + description;
    }
}


class ComplaintManager {
    private HostelComplaint[] list = new HostelComplaint[100];
    private int count = 0;
    private final String dataFile = "hostel_data.ser";
    private final String reportFile = "hostel_report.txt";

    private HostelComplaint findById(String ticketId) {
        for (int i = 0; i < count; i++) {
            if (list[i].getTicketId().equals(ticketId)) return list[i];
        }
        return null;
    }

    public synchronized void addComplaint(HostelComplaint c) throws InvalidComplaintException {
        if (count >= list.length) {
            throw new InvalidComplaintException("Storage array is full (Max 100 complaints).");
        }
        list[count++] = c;
    }

    public synchronized HostelComplaint[] getComplaintsArray() { return list; }
    public synchronized int getCount() { return count; }

    public synchronized void markResolved(String ticketId) {
        HostelComplaint c = findById(ticketId);
        if (c != null) c.setStatus("RESOLVED");
    }

    public synchronized void escalateTicket(String ticketId) {
        HostelComplaint c = findById(ticketId);
        if (c != null) c.escalatePriority();
    }

    
    public synchronized void saveToFile() throws IOException {
        ObjectOutputStream oos = null;
        try {
            oos = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(dataFile)));
            oos.writeInt(count);
            for (int i = 0; i < count; i++) {
                oos.writeObject(list[i]);
            }
            oos.flush();
        } finally {
            if (oos != null) oos.close(); 
        }
    }

  
    public synchronized void loadFromFile() throws IOException, ClassNotFoundException {
        File f = new File(dataFile);
        if (!f.exists()) return;

        ObjectInputStream ois = null;
        try {
            ois = new ObjectInputStream(new BufferedInputStream(new FileInputStream(f)));
            int savedCount = ois.readInt();
            count = 0;
            for (int i = 0; i < savedCount; i++) {
                list[count++] = (HostelComplaint) ois.readObject();
            }
        } finally {
            if (ois != null) ois.close();
        }
    }

    
    public synchronized String exportTextReport() throws IOException {
        PrintStream ps = null;
        try {
            ps = new PrintStream(new BufferedOutputStream(new FileOutputStream(reportFile)));
            ps.println("=== HOSTEL MAINTENANCE & COMPLAINT REPORT ===");
            ps.println("Total Active Records: " + count);
            ps.println("---------------------------------------------");
            for (int i = 0; i < count; i++) {
                ps.println((i + 1) + ". " + list[i].getSummary());
            }
        } finally {
            if (ps != null) ps.close();
        }
        return new File(reportFile).getAbsolutePath();
    }
}

public class HostelComplaintSystem extends JFrame implements ActionListener {

    private final String[] BLOCKS = {"Block-A", "Block-B", "Block-C", "Hostel-Annex"};
    private final String[] CATEGORIES = {"Electrical", "Plumbing", "Wi-Fi / Internet", "Carpentry", "Cleanliness"};
    private final String[] PRIORITIES = {"Low", "Medium", "High"};

    private final ComplaintManager manager = new ComplaintManager();

    private JTextField txtName, txtRoom, txtDescription;
    private JComboBox<String> cmbBlock, cmbCategory, cmbPriority;
    private DefaultTableModel tableModel;
    private JTable table;
    private JLabel lblStatus;
    private JButton btnAdd, btnResolve, btnEscalate, btnExport;
    private AutoSaveThread backgroundThread;

  
    public static class TicketValidator {
        public static Integer validateInput(String name, String roomText, String desc)
                throws InvalidComplaintException {
            if (name == null || name.trim().isEmpty())
                throw new InvalidComplaintException("Student Name cannot be empty.");
            if (roomText == null || roomText.trim().isEmpty())
                throw new InvalidComplaintException("Room Number cannot be empty.");

            Integer roomNumber;
            try {
                roomNumber = Integer.valueOf(roomText.trim());
            } catch (NumberFormatException ex) {
                throw new InvalidComplaintException("Room Number must be a valid number (100 - 999).");
            }

            if (roomNumber < 100 || roomNumber > 999)
                throw new InvalidComplaintException("Room Number must be a 3-digit room number (100 - 999).");
            if (desc == null || desc.trim().isEmpty())
                throw new InvalidComplaintException("Complaint Description cannot be empty.");

            return roomNumber;
        }
    }


    public class AutoSaveThread extends Thread {
        private volatile boolean running = true;

        public void stopThread() {
            running = false;
            this.interrupt();
        }

        @Override
        public void run() {
            int saveCycle = 0;
            while (running) {
                try {
                    Thread.sleep(15000);
                    saveCycle++;
                    manager.saveToFile();
                    lblStatus.setText(" [AutoSaveThread Cycle #" + saveCycle +
                            "]: Data serialized to hostel_data.ser | Total Tickets: " + manager.getCount());
                } catch (InterruptedException e) {
                    break;
                } catch (IOException e) {
                    lblStatus.setText(" [AutoSaveThread Error]: " + e.getMessage());
                }
            }
        }
    }

    public HostelComplaintSystem() {
        super("Hostel Maintenance and Complaint Tracking System");
        setSize(920, 560);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        setupGUI();
        initializeRecords();

        backgroundThread = new AutoSaveThread();
        backgroundThread.setDaemon(true);
        backgroundThread.start();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                backgroundThread.stopThread();
                try { manager.saveToFile(); } catch (IOException ignored) { }
            }
        });
    }

    private void addFormRow(JPanel panel, String label, JComponent field) {
        panel.add(new JLabel(label));
        panel.add(field);
    }

    private void setupGUI() {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));

        JLabel title = new JLabel("Hostel Maintenance & Complaint Tracking System", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 18));
        root.add(title, BorderLayout.NORTH);

       
        JPanel formPanel = new JPanel(new GridLayout(13, 1, 4, 4));
        formPanel.setBorder(new TitledBorder("New Complaint Form"));
        formPanel.setPreferredSize(new Dimension(280, 0));

        txtName = new JTextField();
        cmbBlock = new JComboBox<String>(BLOCKS);
        txtRoom = new JTextField();
        cmbCategory = new JComboBox<String>(CATEGORIES);
        cmbPriority = new JComboBox<String>(PRIORITIES);
        txtDescription = new JTextField();
        btnAdd = new JButton("Submit Complaint");
        btnAdd.addActionListener(this);

        addFormRow(formPanel, "Student Name:", txtName);
        addFormRow(formPanel, "Hostel Block:", cmbBlock);
        addFormRow(formPanel, "Room No (100-999):", txtRoom);
        addFormRow(formPanel, "Issue Category:", cmbCategory);
        addFormRow(formPanel, "Priority:", cmbPriority);
        addFormRow(formPanel, "Short Description:", txtDescription);
        formPanel.add(btnAdd);
        root.add(formPanel, BorderLayout.WEST);

       
        String[] cols = {"Ticket ID", "Student Name", "Block", "Room", "Category", "Priority", "Status", "Description"};
        tableModel = new DefaultTableModel(cols, 0);
        table = new JTable(tableModel);
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(new TitledBorder("Registered Hostel Complaints"));
        root.add(scrollPane, BorderLayout.CENTER);

     
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 5));
        btnResolve = new JButton("Mark Selected as RESOLVED");
        btnEscalate = new JButton("Escalate Selected Priority");
        btnExport = new JButton("Export Text Report ");

        btnResolve.addActionListener(this);
        btnEscalate.addActionListener(this);
        btnExport.addActionListener(this);

        buttonPanel.add(btnResolve);
        buttonPanel.add(btnEscalate);
        buttonPanel.add(btnExport);

        lblStatus = new JLabel(" Status: Ready");
        JPanel bottomPanel = new JPanel(new BorderLayout(5, 5));
        bottomPanel.add(buttonPanel, BorderLayout.NORTH);
        bottomPanel.add(lblStatus, BorderLayout.SOUTH);

        root.add(bottomPanel, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private void initializeRecords() {
        try {
            manager.loadFromFile();
            if (manager.getCount() == 0) {
                manager.addComplaint(new HostelComplaint(
                        "TKT-101", "Anshul Gaur", "Block-A", Integer.valueOf(302),
                        "Wi-Fi / Internet", "High", "LAN port not working"));
                
                manager.saveToFile();
            }
            refreshTableData();
            updateStatus("Loaded existing complaints");
        } catch (Exception e) {
            lblStatus.setText(" Status: Starting fresh database.");
        }
    }

    private void refreshTableData() {
        tableModel.setRowCount(0);
        HostelComplaint[] arr = manager.getComplaintsArray();
        for (int i = 0; i < manager.getCount(); i++) {
            tableModel.addRow(arr[i].toTableRow());
        }
    }

    private void updateStatus(String msg) {
        lblStatus.setText(" Status: " + msg + " | Total Tickets: " + manager.getCount());
    }

    private String getSelectedTicketId() {
        int row = table.getSelectedRow();
        if (row == -1) {
            JOptionPane.showMessageDialog(this, "Select a complaint from the table first.");
            return null;
        }
        return (String) tableModel.getValueAt(row, 0);
    }

    
    @Override
    public void actionPerformed(ActionEvent e) {
        Object src = e.getSource();

        if (src == btnAdd) {
            try {
                Integer roomNo = TicketValidator.validateInput(
                        txtName.getText(), txtRoom.getText(), txtDescription.getText());
                String ticketId = "TKT-" + (101 + manager.getCount());

                HostelComplaint ticket = new HostelComplaint(
                        ticketId, txtName.getText().trim(), (String) cmbBlock.getSelectedItem(),
                        roomNo, (String) cmbCategory.getSelectedItem(),
                        (String) cmbPriority.getSelectedItem(), txtDescription.getText().trim());

                manager.addComplaint(ticket);
                manager.saveToFile();
                refreshTableData();

                txtName.setText("");
                txtRoom.setText("");
                txtDescription.setText("");
                updateStatus("Added Ticket " + ticketId);
                JOptionPane.showMessageDialog(this, "Complaint Registered: " + ticketId);

            } catch (InvalidComplaintException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Validation Error", JOptionPane.WARNING_MESSAGE);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "File Error: " + ex.getMessage(), "I/O Error", JOptionPane.ERROR_MESSAGE);
            } finally {
                System.out.println("Complaint form action completed.");
            }

        } else if (src == btnResolve || src == btnEscalate) {
            String id = getSelectedTicketId();
            if (id == null) return;

            if (src == btnResolve) {
                manager.markResolved(id);
                updateStatus("Marked " + id + " as RESOLVED");
            } else {
                manager.escalateTicket(id);
                updateStatus("Escalated priority for " + id);
            }
            try { manager.saveToFile(); } catch (IOException ignored) { }
            refreshTableData();

        } else if (src == btnExport) {
            try {
                JOptionPane.showMessageDialog(this, "Report written to:\n" + manager.exportTextReport());
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Export Error: " + ex.getMessage());
            }
        }
    }

    public static void main(String[] args) {
        HostelComplaintSystem frame = new HostelComplaintSystem();
        frame.setVisible(true);
    }
}