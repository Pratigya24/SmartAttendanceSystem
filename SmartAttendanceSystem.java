import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

public class SmartAttendanceSystem extends JFrame {
    private static final long serialVersionUID = 1L;
    private static Map<String, String> teacherCredentials = new HashMap<>();
    private static Map<String, String> studentCredentials = new HashMap<>();
    private static List<String> subjectsGlobal = new ArrayList<>();
    private static Map<String, List<AttendanceRecord>> attendanceDataGlobal = new HashMap<>();
    private static List<Student> studentsGlobal = new ArrayList<>();
    private static double attendanceCriteriaGlobal = 75.0;
    private static Map<String, List<Message>> messagesGlobal = new HashMap<>();
    private static Map<String, List<LectureSchedule>> lectureSchedulesGlobal = new HashMap<>();
    private static final String DATA_FILE = "attendance_data.dat";
    private static Map<String, ScannerSession> activeScannerSessions = new ConcurrentHashMap<>();
    private static List<String> sectionsGlobal = new ArrayList<>();

    private String currentUser;
    private String userType;
    private String selectedDate = null;
    private String selectedSection = null;
    private JTable table;
    private DefaultTableModel model;
    private JLabel percentageLabel;
    private JComboBox<String> subjectComboBox;
    private JComboBox<String> sectionComboBox;
    private JTextField dateField;
    private JLabel scannerStatusLabel;
    private List<String> subjects;
    private Map<String, List<AttendanceRecord>> attendanceData;
    private List<Student> students;
    private double attendanceCriteria;
    private Map<String, List<Message>> messages;
    private Map<String, List<LectureSchedule>> lectureSchedules;
    private List<String> sections;
    
    private final Color PRIMARY = new Color(220, 38, 38);
    private final Color SECONDARY = new Color(185, 28, 28);
    private final Color SUCCESS = new Color(16, 185, 129);
    private final Color DANGER = new Color(239, 68, 68);
    private final Color WARNING = new Color(245, 158, 11);
    private final Color INFO = new Color(59, 130, 246);
    private final Color BG_LIGHT = new Color(249, 250, 251);
    private final Color TEXT_DARK = new Color(17, 24, 39);

    static {
        teacherCredentials.put("teacher_ram", "pass123");
    }

    public static class Student implements Serializable, Comparable<Student> {
    private static final long serialVersionUID = 1L;
    String name, rollNo, section;
    int batch;
    
    Student(String name, String rollNo, String section) {
        this.name = name;
        this.rollNo = rollNo;
        this.section = section != null ? section : "UNKNOWN"; // NULL CHECK
        try {
            if (rollNo != null && rollNo.length() >= 4) {
                this.batch = Integer.parseInt(rollNo.substring(0, 4));
            } else {
                this.batch = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
            }
        } catch (NumberFormatException e) {
            this.batch = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        }
    }
    
    @Override
    public String toString() {
        return rollNo + " - " + name + " [Sec " + section + "] (" + batch + ")";
    }
    
    @Override
    public int compareTo(Student other) {
        // NULL-SAFE COMPARISON
        if (this.section == null && other.section == null) {
            return this.rollNo.compareTo(other.rollNo);
        }
        if (this.section == null) return 1;  // null values go last
        if (other.section == null) return -1;
        
        int secCompare = this.section.compareTo(other.section);
        if (secCompare != 0) return secCompare;
        return this.rollNo.compareTo(other.rollNo);
    }
}
    public static class AttendanceRecord implements Serializable {
        private static final long serialVersionUID = 1L;
        String date, studentName, rollNo, section;
        boolean present;
        AttendanceRecord(String date, String studentName, String rollNo, String section, boolean present) {
            this.date = date;
            this.studentName = studentName;
            this.rollNo = rollNo;
            this.section = section;
            this.present = present;
        }
    }
    
    public static class Message implements Serializable {
        private static final long serialVersionUID = 1L;
        String from, to, subject, message, timestamp;
        Message(String from, String to, String subject, String message) {
            this.from = from;
            this.to = to;
            this.subject = subject;
            this.message = message;
            this.timestamp = new SimpleDateFormat("dd-MM-yyyy HH:mm").format(new Date());
        }
    }
    
    public static class LectureSchedule implements Serializable {
        private static final long serialVersionUID = 1L;
        String subject, startTime, endTime;
        int lectureNumber;
        LectureSchedule(String subject, String startTime, String endTime, int lectureNumber) {
            this.subject = subject;
            this.startTime = startTime;
            this.endTime = endTime;
            this.lectureNumber = lectureNumber;
        }
    }
    static class ScannerSession {
        String teacherName, subject, className, qrCode, section;
        long startTime, durationMinutes;
        Set<String> scannedRollNumbers;
        ScannerSession(String teacher, String subject, String className, String section, long duration) {
            this.teacherName = teacher;
            this.subject = subject;
            this.className = className;
            this.section = section;
            this.startTime = System.currentTimeMillis();
            this.durationMinutes = duration;
            this.scannedRollNumbers = new HashSet<>();
            this.qrCode = "QR-" + teacher + "-" + subject + "-" + section + "-" + System.currentTimeMillis();
        }
        boolean isActive() {
            return (System.currentTimeMillis() - startTime) < (durationMinutes * 60 * 1000);
        }
        long getRemainingSeconds() {
            long remaining = (durationMinutes * 60 * 1000) - (System.currentTimeMillis() - startTime);
            return remaining > 0 ? remaining / 1000 : 0;
        }
    }

    public SmartAttendanceSystem(String user, String type) {
        try {
            System.out.println("Creating SmartAttendanceSystem for " + user + " as " + type);
            
            this.currentUser = user;
            this.userType = type.toLowerCase();
            setTitle("Smart Attendance - " + type.toUpperCase());
            setSize(1350, 780);
            setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            setLocationRelativeTo(null);
            
            subjects = subjectsGlobal;
            attendanceData = attendanceDataGlobal;
            students = studentsGlobal;
            attendanceCriteria = attendanceCriteriaGlobal;
            messages = messagesGlobal;
            lectureSchedules = lectureSchedulesGlobal;
            sections = sectionsGlobal;
            
            if (subjects.isEmpty()) initializeDefaultData();
            if (sections.isEmpty()) initializeDefaultSections();
            Set<String> uniqueSections = new LinkedHashSet<>(sections);
        sections.clear();
        sections.addAll(uniqueSections);
        sectionsGlobal.clear();
        sectionsGlobal.addAll(uniqueSections);
        System.out.println("Cleaned sections. Total unique: " + sections.size());
         int fixedStudents = 0;
        for (Student s : students) {
            if (s.section == null || s.section.trim().isEmpty()) {
                s.section = "UNKNOWN";
                fixedStudents++;
            }
        }
        if (fixedStudents > 0) {
            System.out.println("Fixed " + fixedStudents + " students with null/empty sections");
            saveData();
        }        
            // Create UI components
            JPanel mainPanel = new JPanel(new BorderLayout(12, 12));
            mainPanel.setBackground(BG_LIGHT);
            mainPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
            mainPanel.add(createHeaderPanel(), BorderLayout.NORTH);
            mainPanel.add(createCenterPanel(), BorderLayout.CENTER);
            mainPanel.add(createBottomPanel(), BorderLayout.SOUTH);
            add(mainPanel);
            
            addWindowListener(new WindowAdapter() {
                public void windowClosing(WindowEvent e) { saveData(); }
            });
            
            // TEACHER MODE INITIALIZATION - After UI is created
            if (userType.equals("teacher")) {
                System.out.println("Initializing teacher mode...");
                
                // Use invokeLater to ensure UI is fully built
                SwingUtilities.invokeLater(() -> {
                    if (sectionComboBox != null && sectionComboBox.getItemCount() > 0) {
                        sectionComboBox.setSelectedIndex(0);
                        selectedSection = (String) sectionComboBox.getSelectedItem();
                        System.out.println("Selected section: " + selectedSection);
                    }
                    if (subjectComboBox != null && subjectComboBox.getItemCount() > 0) {
                        subjectComboBox.setSelectedIndex(0);
                        System.out.println("Loading initial attendance...");
                        loadAttendanceForSubject();
                    }
                });
            } else if (userType.equals("student")) {
                loadStudentAttendance();
                new javax.swing.Timer(2000, e -> updateScannerStatus()).start();
            }
            
            System.out.println("SmartAttendanceSystem created successfully!");
            
        } catch (Exception e) {
            System.err.println("Error in constructor: " + e.getMessage());
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Error: " + e.getMessage());
        }
    }

    private void initializeDefaultData() {
        String[] subs = {"AI", "CAPP", "OS", "OOTS", "English"};
        for (String s : subs) {
            subjects.add(s);
            attendanceData.put(s, new ArrayList<>());
        }
    }
    
   private void initializeDefaultSections() {
    // Use LinkedHashSet to avoid duplicates
    Set<String> defaultSections = new LinkedHashSet<>();
defaultSections.add("CSE A");
    defaultSections.add("CSE B");
    defaultSections.add("CSE R");
    defaultSections.add("MTECH INT");
    
    // Clear and add
    sections.clear();
    sections.addAll(defaultSections);
}
    
    private void updateScannerStatus() {
        if (scannerStatusLabel == null) return;
        int count = 0;
        for (ScannerSession s : activeScannerSessions.values()) if (s.isActive()) count++;
        if (count > 0) {
            scannerStatusLabel.setText("🔴 " + count + " Active");
            scannerStatusLabel.setForeground(SUCCESS);
        } else {
            scannerStatusLabel.setText("⚪ No Active");
            scannerStatusLabel.setForeground(new Color(107, 114, 128));
        }
    }

    private String getCurrentLectureInfo() {
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm");
        String currentTime = timeFormat.format(new Date());
        for (Map.Entry<String, List<LectureSchedule>> entry : lectureSchedules.entrySet()) {
            for (LectureSchedule schedule : entry.getValue()) {
                if (isTimeBetween(currentTime, schedule.startTime, schedule.endTime)) {
                    return "📖 " + schedule.subject + " (L" + schedule.lectureNumber + ")";
                }
            }
        }
        return "📖 No Lecture";
    }

    private boolean isTimeBetween(String current, String start, String end) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("HH:mm");
            Date currentTime = sdf.parse(current);
            Date startTime = sdf.parse(start);
            Date endTime = sdf.parse(end);
            return currentTime.compareTo(startTime) >= 0 && currentTime.compareTo(endTime) <= 0;
        } catch (Exception e) {
            return false;
        }
    }

    // ========== FIXED CREATE HEADER PANEL ==========
    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout(15, 15));
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(229, 231, 235), 2),
            BorderFactory.createEmptyBorder(25, 30, 25, 30)));

        JPanel leftTitle = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 0));
        leftTitle.setBackground(Color.WHITE);
        JPanel text = new JPanel(new BorderLayout(5, 3));
        text.setBackground(Color.WHITE);
        JLabel title = new JLabel("Smart Attendance System");
        title.setFont(new Font("Segoe UI", Font.BOLD, 28));
        title.setForeground(PRIMARY);
        text.add(title, BorderLayout.NORTH);
        JLabel college = new JLabel("NOIDA INSTITUTE OF ENGINEERING AND TECHNOLOGY, Greater Noida");
        college.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        college.setForeground(new Color(107, 114, 128));
        text.add(college, BorderLayout.CENTER);
        JLabel user = new JLabel("👤 " + currentUser + " (" + userType.toUpperCase() + ")");
        user.setFont(new Font("Segoe UI", Font.BOLD, 13));
        user.setForeground(TEXT_DARK);
        text.add(user, BorderLayout.SOUTH);
        leftTitle.add(text);

        JPanel right = new JPanel(new BorderLayout(10, 10));
        right.setBackground(Color.WHITE);
        
        if (userType.equals("teacher")) {
            JLabel lectureInfo = new JLabel(getCurrentLectureInfo());
            lectureInfo.setFont(new Font("Segoe UI", Font.BOLD, 13));
            lectureInfo.setForeground(INFO);
            lectureInfo.setHorizontalAlignment(SwingConstants.RIGHT);
            right.add(lectureInfo, BorderLayout.NORTH);
            new javax.swing.Timer(60000, e -> lectureInfo.setText(getCurrentLectureInfo())).start();
        }
        
        if (userType.equals("student")) {
            JPanel info = new JPanel(new BorderLayout(5, 5));
            info.setBackground(Color.WHITE);
            percentageLabel = new JLabel("0.0%");
            percentageLabel.setFont(new Font("Segoe UI", Font.BOLD, 32));
            percentageLabel.setForeground(SUCCESS);
            percentageLabel.setHorizontalAlignment(SwingConstants.RIGHT);
            info.add(percentageLabel, BorderLayout.NORTH);
            scannerStatusLabel = new JLabel("⚪ No Active");
            scannerStatusLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
            scannerStatusLabel.setForeground(new Color(107, 114, 128));
            scannerStatusLabel.setHorizontalAlignment(SwingConstants.RIGHT);
            info.add(scannerStatusLabel, BorderLayout.CENTER);
            right.add(info, BorderLayout.NORTH);
        }
        
        JButton logout = new JButton("🚪 Logout");
        logout.setFont(new Font("Segoe UI", Font.BOLD, 13));
        logout.setBackground(DANGER);
        logout.setForeground(Color.WHITE);
        logout.setFocusPainted(false);
        logout.setBorderPainted(false);
        logout.setPreferredSize(new Dimension(120, 38));
        logout.setCursor(new Cursor(Cursor.HAND_CURSOR));
        logout.addActionListener(e -> { saveData(); dispose(); showLoginScreen(); });
        right.add(logout, BorderLayout.SOUTH);

        JPanel titlePanel = new JPanel(new BorderLayout());
        titlePanel.setBackground(Color.WHITE);
        titlePanel.add(leftTitle, BorderLayout.WEST);
        titlePanel.add(right, BorderLayout.EAST);
        header.add(titlePanel, BorderLayout.NORTH);

        // ========== FIXED TEACHER CONTROLS ==========
        if (userType.equals("teacher")) {
            JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
            controls.setBackground(Color.WHITE);
            
            // SECTION COMBO - Fixed initialization
            controls.add(new JLabel("📑 Section:"));
            sectionComboBox = new JComboBox<>();
            for (String s : sections) {
                sectionComboBox.addItem(s);
            }
            sectionComboBox.setPreferredSize(new Dimension(80, 35));
            sectionComboBox.setFont(new Font("Segoe UI", Font.BOLD, 13));
            
            // Set initial selection BEFORE adding listener
            if (sectionComboBox.getItemCount() > 0) {
                sectionComboBox.setSelectedIndex(0);
                selectedSection = (String) sectionComboBox.getSelectedItem();
            }
            
            // Add listener AFTER initial selection
            sectionComboBox.addActionListener(e -> {
                String newSection = (String) sectionComboBox.getSelectedItem();
                if (newSection != null && !newSection.equals(selectedSection)) {
                    selectedSection = newSection;
                    System.out.println("Section changed to: " + selectedSection);
                    loadAttendanceForSubject();
                }
            });
            controls.add(sectionComboBox);
            
            // SUBJECT COMBO - Fixed initialization
            controls.add(new JLabel("📚 Subject:"));
            subjectComboBox = new JComboBox<>();
            for (String s : subjects) {
                subjectComboBox.addItem(s);
            }
            subjectComboBox.setPreferredSize(new Dimension(120, 35));
            subjectComboBox.setFont(new Font("Segoe UI", Font.BOLD, 13));
            
            // Set initial selection BEFORE adding listener
            if (subjectComboBox.getItemCount() > 0) {
                subjectComboBox.setSelectedIndex(0);
            }
            
            // Add listener AFTER initial selection
            subjectComboBox.addActionListener(e -> {
                System.out.println("Subject changed, loading attendance...");
                loadAttendanceForSubject();
            });
            controls.add(subjectComboBox);
            
            // DATE FIELD
            controls.add(new JLabel("📅 Date:"));
            dateField = new JTextField(10);
            dateField.setPreferredSize(new Dimension(100, 35));
            dateField.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            controls.add(dateField);
            
            // BUTTONS
            addButton(controls, "Today", INFO, e -> {
                dateField.setText(new SimpleDateFormat("dd-MM-yyyy").format(new Date()));
                selectedDate = dateField.getText();
                loadAttendanceForSubject();
            });
            
            addButton(controls, "Filter", SUCCESS, e -> {
                String d = dateField.getText().trim();
                if (!d.isEmpty() && isValidDate(d)) {
                    selectedDate = d;
                    loadAttendanceForSubject();
                } else if (!d.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Invalid date format! Use: dd-MM-yyyy");
                }
            });
            
            addButton(controls, "Clear", WARNING, e -> {
                dateField.setText("");
                selectedDate = null;
                loadAttendanceForSubject();
            });
            
            addButton(controls, "Students", PRIMARY, e -> showManageStudentsDialog());
            addButton(controls, "Sections", new Color(236, 72, 153), e -> manageSections());
            addButton(controls, "Batch", new Color(249, 115, 22), e -> showBatchWiseStudents());
            addButton(controls, "Schedule", new Color(139, 92, 246), e -> manageLectureSchedule());
            addButton(controls, "Scanner", new Color(20, 184, 166), e -> startScannerSession());
            addButton(controls, "All Data", SECONDARY, e -> showAllStudentData());
            addButton(controls, "CSV", new Color(5, 150, 105), e -> exportToCSV());
            addButton(controls, "Inbox", INFO, e -> showStudentInbox());
            
            header.add(controls, BorderLayout.SOUTH);
        } else if (userType.equals("admin")) {
            JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
            controls.setBackground(Color.WHITE);
            addButton(controls, "Dashboard", PRIMARY, e -> showAdminDashboard());
            addButton(controls, "Students", INFO, e -> showAllStudentsAdmin());
            addButton(controls, "Teachers", new Color(139, 92, 246), e -> manageTeachers());
            addButton(controls, "Analytics", SUCCESS, e -> showAnalytics());
            addButton(controls, "Export", new Color(5, 150, 105), e -> exportAllDataCSV());
            addButton(controls, "Reports", WARNING, e -> generateReports());
            header.add(controls, BorderLayout.SOUTH);
        }
        return header;
    }
    // STUDENT INBOX 
private void showStudentInbox() {
    JDialog d = new JDialog(this, "📬 My Inbox", true);
    d.setSize(900, 600);
    d.setLocationRelativeTo(this);
    
    JPanel main = new JPanel(new BorderLayout(10, 10));
    main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    main.setBackground(Color.WHITE);
    
    // Header
    JPanel header = new JPanel(new BorderLayout());
    header.setBackground(Color.WHITE);
    header.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
    
    JLabel title = new JLabel("📬 My Inbox");
    title.setFont(new Font("Segoe UI", Font.BOLD, 20));
    title.setForeground(PRIMARY);
    header.add(title, BorderLayout.WEST);
    
    // Get messages for current student
    List<Message> myMessages = messages.getOrDefault(currentUser, new ArrayList<>());
    
    JLabel count = new JLabel(myMessages.size() + " message(s)");
    count.setFont(new Font("Segoe UI", Font.BOLD, 14));
    count.setForeground(new Color(107, 114, 128));
    header.add(count, BorderLayout.EAST);
    
    main.add(header, BorderLayout.NORTH);
    
    // Table
    String[] cols = {"From", "Subject", "Date & Time", "Message"};
    DefaultTableModel model = new DefaultTableModel(cols, 0) {
        public boolean isCellEditable(int r, int c) { return false; }
    };
    
    // Add messages (newest first)
    List<Message> sortedMessages = new ArrayList<>(myMessages);
    sortedMessages.sort((a, b) -> b.timestamp.compareTo(a.timestamp));
    
    for (Message msg : sortedMessages) {
        model.addRow(new Object[]{
            msg.from,
            msg.subject,
            msg.timestamp,
            msg.message
        });
    }
    
    JTable table = new JTable(model);
    table.setRowHeight(40);
    table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
    table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
    table.getTableHeader().setBackground(PRIMARY);
    table.getTableHeader().setForeground(Color.WHITE);
    
    // Column widths
    table.getColumnModel().getColumn(0).setPreferredWidth(120); // From
    table.getColumnModel().getColumn(1).setPreferredWidth(200); // Subject
    table.getColumnModel().getColumn(2).setPreferredWidth(130); // Time
    table.getColumnModel().getColumn(3).setPreferredWidth(350); // Message
    
    // Enable text wrapping in message column
    table.getColumnModel().getColumn(3).setCellRenderer(new DefaultTableCellRenderer() {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            JTextArea textArea = new JTextArea(value != null ? value.toString() : "");
            textArea.setLineWrap(true);
            textArea.setWrapStyleWord(true);
            textArea.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            textArea.setBackground(isSelected ? table.getSelectionBackground() : table.getBackground());
            textArea.setForeground(isSelected ? table.getSelectionForeground() : table.getForeground());
            return textArea;
        }
    });
    
    JScrollPane scroll = new JScrollPane(table);
    main.add(scroll, BorderLayout.CENTER);
    
    // Buttons
    JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
    btnPanel.setBackground(Color.WHITE);
    
    JButton viewBtn = new JButton("👁 View Full");
    viewBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
    viewBtn.setBackground(INFO);
    viewBtn.setForeground(Color.WHITE);
    viewBtn.setFocusPainted(false);
    viewBtn.setBorderPainted(false);
    viewBtn.setPreferredSize(new Dimension(130, 40));
    viewBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
    viewBtn.addActionListener(e -> {
        int row = table.getSelectedRow();
        if (row >= 0) {
            Message msg = sortedMessages.get(row);
            showFullMessage(msg);
        } else {
            JOptionPane.showMessageDialog(d, 
                "⚠ Please select a message first!",
                "No Selection",
                JOptionPane.WARNING_MESSAGE);
        }
    });
    
    JButton deleteBtn = new JButton("🗑 Delete");
    deleteBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
    deleteBtn.setBackground(DANGER);
    deleteBtn.setForeground(Color.WHITE);
    deleteBtn.setFocusPainted(false);
    deleteBtn.setBorderPainted(false);
    deleteBtn.setPreferredSize(new Dimension(120, 40));
    deleteBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
    deleteBtn.addActionListener(e -> {
        int row = table.getSelectedRow();
        if (row >= 0) {
            int confirm = JOptionPane.showConfirmDialog(d,
                "Delete this message?",
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION);
            
            if (confirm == JOptionPane.YES_OPTION) {
                Message msg = sortedMessages.get(row);
                myMessages.remove(msg);
                sortedMessages.remove(row);
                model.removeRow(row);
                count.setText(myMessages.size() + " message(s)");
                saveData();
                JOptionPane.showMessageDialog(d, "✅ Message deleted!");
            }
        } else {
            JOptionPane.showMessageDialog(d, 
                "⚠ Please select a message first!",
                "No Selection",
                JOptionPane.WARNING_MESSAGE);
        }
    });
    
    JButton replyBtn = new JButton("↩ Reply");
    replyBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
    replyBtn.setBackground(SUCCESS);
    replyBtn.setForeground(Color.WHITE);
    replyBtn.setFocusPainted(false);
    replyBtn.setBorderPainted(false);
    replyBtn.setPreferredSize(new Dimension(120, 40));
    replyBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
    replyBtn.addActionListener(e -> {
        int row = table.getSelectedRow();
        if (row >= 0) {
            Message msg = sortedMessages.get(row);
            d.dispose();
            sendMessage(); // Opens send message dialog
        } else {
            JOptionPane.showMessageDialog(d, 
                "⚠ Please select a message first!",
                "No Selection",
                JOptionPane.WARNING_MESSAGE);
        }
    });
    
    JButton closeBtn = new JButton("✖ Close");
    closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
    closeBtn.setBackground(new Color(107, 114, 128));
    closeBtn.setForeground(Color.WHITE);
    closeBtn.setFocusPainted(false);
    closeBtn.setBorderPainted(false);
    closeBtn.setPreferredSize(new Dimension(120, 40));
    closeBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
    closeBtn.addActionListener(e -> d.dispose());
    
    btnPanel.add(viewBtn);
    btnPanel.add(replyBtn);
    btnPanel.add(deleteBtn);
    btnPanel.add(closeBtn);
    main.add(btnPanel, BorderLayout.SOUTH);
    
    d.add(main);
    d.setVisible(true);
}

// SHOW FULL MESSAGE IN POPUP
private void showFullMessage(Message msg) {
    JDialog d = new JDialog(this, "📧 Message Details", true);
    d.setSize(600, 500);
    d.setLocationRelativeTo(this);
    
    JPanel main = new JPanel(new BorderLayout(10, 10));
    main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    main.setBackground(Color.WHITE);
    
    // Message details
    JPanel details = new JPanel(new GridLayout(4, 1, 5, 8));
    details.setBackground(Color.WHITE);
    details.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
    
    JLabel fromLabel = new JLabel("From: " + msg.from);
    fromLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
    details.add(fromLabel);
    
    JLabel subLabel = new JLabel("Subject: " + msg.subject);
    subLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
    details.add(subLabel);
    
    JLabel timeLabel = new JLabel("Date & Time: " + msg.timestamp);
    timeLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
    timeLabel.setForeground(new Color(107, 114, 128));
    details.add(timeLabel);
    
    JLabel msgHeader = new JLabel("Message:");
    msgHeader.setFont(new Font("Segoe UI", Font.BOLD, 14));
    details.add(msgHeader);
    
    main.add(details, BorderLayout.NORTH);
    
    // Message content
    JTextArea messageArea = new JTextArea(msg.message);
    messageArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    messageArea.setLineWrap(true);
    messageArea.setWrapStyleWord(true);
    messageArea.setEditable(false);
    messageArea.setBackground(new Color(249, 250, 251));
    messageArea.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
    
    JScrollPane scroll = new JScrollPane(messageArea);
    main.add(scroll, BorderLayout.CENTER);
    
    // Close button
    JButton closeBtn = new JButton("✖ Close");
    closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
    closeBtn.setBackground(new Color(107, 114, 128));
    closeBtn.setForeground(Color.WHITE);
    closeBtn.setFocusPainted(false);
    closeBtn.setBorderPainted(false);
    closeBtn.setPreferredSize(new Dimension(120, 40));
    closeBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
    closeBtn.addActionListener(e -> d.dispose());
    
    JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
    btnPanel.setBackground(Color.WHITE);
    btnPanel.add(closeBtn);
    main.add(btnPanel, BorderLayout.SOUTH);
    
    d.add(main);
    d.setVisible(true);
}

    private void addButton(JPanel p, String t, Color c, ActionListener a) {
        JButton b = new JButton(t);
        b.setFont(new Font("Segoe UI", Font.BOLD, 11));
        b.setBackground(c);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setPreferredSize(new Dimension(75, 35));
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.addActionListener(a);
        p.add(b);
    }

    private boolean isValidDate(String d) {
        SimpleDateFormat sdf = new SimpleDateFormat("dd-MM-yyyy");
        sdf.setLenient(false);
        try { sdf.parse(d); return true; } catch (Exception e) { return false; }
    }

    // CSV EXPORT - TEACHER
    private void exportToCSV() {
        try {
            String filename = "Attendance_Sec" + selectedSection + "_" + subjectComboBox.getSelectedItem() + "_" + 
                             new SimpleDateFormat("yyyyMMdd").format(new Date()) + ".csv";
            FileWriter writer = new FileWriter(filename);
            writer.append("Section,Subject,Roll,Name,Date,Status\n");
            String sub = (String) subjectComboBox.getSelectedItem();
            List<AttendanceRecord> recs = attendanceData.get(sub);
            if (recs != null) {
                for (AttendanceRecord r : recs) {
                    if (selectedSection == null || r.section.equals(selectedSection)) {
                        writer.append(r.section + "," + sub + "," + r.rollNo + "," + 
                                    "\"" + r.studentName + "\"," + r.date + "," + 
                                    (r.present ? "Present" : "Absent") + "\n");
                    }
                }
            }
            writer.flush();
            writer.close();
            JOptionPane.showMessageDialog(this, "✅ Exported!\n\nFile: " + filename);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "❌ Failed!");
        }
    }

    // CSV EXPORT - ADMIN
    private void exportAllDataCSV() {
        try {
            String filename = "College_Report_" + new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date()) + ".csv";
            FileWriter writer = new FileWriter(filename);
            writer.append("Roll,Name,Section,Batch,Subject,Total,Present,Absent,Percentage\n");
            Collections.sort(students);
            for (Student s : students) {
                for (String sub : subjects) {
                    List<AttendanceRecord> recs = attendanceData.get(sub);
                    int tot = 0, pre = 0;
                    if (recs != null) {
                        for (AttendanceRecord r : recs) {
                            if (r.rollNo.equals(s.rollNo)) { tot++; if (r.present) pre++; }
                        }
                    }
                    if (tot > 0) {
                        double pct = (pre * 100.0 / tot);
                        writer.append(s.rollNo + ",\"" + s.name + "\"," + s.section + "," + s.batch + "," + 
                                    sub + "," + tot + "," + pre + "," + (tot - pre) + "," + 
                                    String.format("%.2f", pct) + "\n");
                    }
                }
            }
            writer.flush();
            writer.close();
            JOptionPane.showMessageDialog(this, "✅ Complete Report!\n\nFile: " + filename);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "❌ Failed!");
        }
    }

    // SECTION MANAGEMENT
    private void manageSections() {
        JDialog d = new JDialog(this, "📑 Manage Sections", true);
        d.setSize(500, 450);
        d.setLocationRelativeTo(this);
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        JLabel info = new JLabel("Sections:");
        info.setFont(new Font("Segoe UI", Font.BOLD, 14));
        main.add(info, BorderLayout.NORTH);
        DefaultListModel<String> lm = new DefaultListModel<>();
        for (String s : sections) lm.addElement(s);
        JList<String> list = new JList<>(lm);
        list.setFont(new Font("Segoe UI", Font.PLAIN, 18));
        main.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel btns = new JPanel(new FlowLayout());
        JButton add = new JButton("➕ Add");
        add.setBackground(SUCCESS);
        add.setForeground(Color.WHITE);
        add.addActionListener(e -> {
            String s = JOptionPane.showInputDialog(d, "Section Name:");
            if (s != null && !s.trim().isEmpty()) {
                String sec = s.trim().toUpperCase();
                if (!sections.contains(sec)) {
                    sections.add(sec);
                    sectionsGlobal.add(sec);
                    lm.addElement(sec);
                    sectionComboBox.addItem(sec);
                    saveData();
                    JOptionPane.showMessageDialog(d, "✅ Added!");
                }
            }
        });
        JButton rem = new JButton("➖ Remove");
        rem.setBackground(DANGER);
        rem.setForeground(Color.WHITE);
        rem.addActionListener(e -> {
            String s = list.getSelectedValue();
            if (s != null && JOptionPane.showConfirmDialog(d, "Remove?") == JOptionPane.YES_OPTION) {
                sections.remove(s);
                sectionsGlobal.remove(s);
                lm.removeElement(s);
                sectionComboBox.removeItem(s);
                saveData();
            }
        });
        JButton cls = new JButton("✖️ Close");
        cls.addActionListener(e -> d.dispose());
        btns.add(add);
        btns.add(rem);
        btns.add(cls);
        main.add(btns, BorderLayout.SOUTH);
        d.add(main);
        d.setVisible(true);
    }

    // ADMIN DASHBOARD - FIXED VERSION
private void showAdminDashboard() {
    try {
        System.out.println("=== Opening Dashboard ===");
        System.out.println("Students: " + students.size());
        System.out.println("Teachers: " + teacherCredentials.size());
        System.out.println("Attendance Data: " + attendanceData.size());
        
        JDialog d = new JDialog(this, "📊 Admin Dashboard", true);
        d.setSize(1200, 700);
        d.setLocationRelativeTo(this);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        
        JPanel main = new JPanel(new BorderLayout(15, 15));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        
        // === STAT CARDS ===
        JPanel stats = new JPanel(new GridLayout(2, 4, 15, 15));
        stats.setBackground(Color.WHITE);
        
        int totalStudents = students.size();
        int totalTeachers = teacherCredentials.size();
        int totalClasses = 0, totalPresent = 0;
        
        // Calculate attendance safely
        if (attendanceData != null && !attendanceData.isEmpty()) {
            for (List<AttendanceRecord> recs : attendanceData.values()) {
                if (recs != null) {
                    for (AttendanceRecord r : recs) {
                        if (r != null) {
                            totalClasses++;
                            if (r.present) totalPresent++;
                        }
                    }
                }
            }
        }
        
        double overallAtt = totalClasses > 0 ? (totalPresent * 100.0 / totalClasses) : 0;
        
        // Add stat cards
        stats.add(createStatCard("👥 Students", String.valueOf(totalStudents), INFO));
        stats.add(createStatCard("👨‍🏫 Teachers", String.valueOf(totalTeachers), new Color(139, 92, 246)));
        stats.add(createStatCard("📚 Subjects", String.valueOf(subjects.size()), SUCCESS));
        stats.add(createStatCard("📑 Sections", String.valueOf(sections.size()), WARNING));
        stats.add(createStatCard("📊 Classes", String.valueOf(totalClasses), new Color(236, 72, 153)));
        stats.add(createStatCard("✅ Present", String.valueOf(totalPresent), SUCCESS));
        stats.add(createStatCard("❌ Absent", String.valueOf(totalClasses - totalPresent), DANGER));
        stats.add(createStatCard("📈 Overall", String.format("%.1f%%", overallAtt), PRIMARY));
        
        main.add(stats, BorderLayout.NORTH);
        
        // === SECTION TABLE ===
        String[] cols = {"Section", "Students", "Avg %", "Safe", "Risk"};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { 
                return false; 
            }
        };
        
        // Initialize section data
        Map<String, Integer> secCount = new HashMap<>();
        Map<String, List<Double>> secAtt = new HashMap<>();
        
        for (String sec : sections) {
            secCount.put(sec, 0);
            secAtt.put(sec, new ArrayList<>());
        }
        
        // Calculate section-wise attendance
        for (Student s : students) {
            if (s == null || s.section == null) continue;
            
            // Ensure section exists in maps
            if (!secCount.containsKey(s.section)) {
                secCount.put(s.section, 0);
                secAtt.put(s.section, new ArrayList<>());
            }
            
            secCount.put(s.section, secCount.get(s.section) + 1);
            
            int tot = 0, pre = 0;
            
            if (attendanceData != null) {
                for (List<AttendanceRecord> recs : attendanceData.values()) {
                    if (recs != null) {
                        for (AttendanceRecord r : recs) {
                            if (r != null && r.rollNo != null && r.rollNo.equals(s.rollNo)) {
                                tot++;
                                if (r.present) pre++;
                            }
                        }
                    }
                }
            }
            
            if (tot > 0) {
                double pct = (pre * 100.0 / tot);
                secAtt.get(s.section).add(pct);
            }
        }
        
        // Add rows to table
        for (String sec : sections) {
            List<Double> attList = secAtt.get(sec);
            double avg = 0;
            int above = 0, below = 0;
            
            if (attList != null && !attList.isEmpty()) {
                double sum = 0;
                for (double pct : attList) {
                    sum += pct;
                    if (pct >= attendanceCriteria) {
                        above++;
                    } else {
                        below++;
                    }
                }
                avg = sum / attList.size();
            }
            
            model.addRow(new Object[]{
                sec,
                secCount.get(sec),
                String.format("%.1f%%", avg),
                above,
                below
            });
        }
        
        JTable table = new JTable(model);
        table.setRowHeight(40);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 14));
        table.getTableHeader().setBackground(PRIMARY);
        table.getTableHeader().setForeground(Color.WHITE);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        
        JScrollPane scrollPane = new JScrollPane(table);
        main.add(scrollPane, BorderLayout.CENTER);
        
        // === CLOSE BUTTON ===
        JButton close = new JButton("✖️ Close");
        close.setFont(new Font("Segoe UI", Font.BOLD, 14));
        close.setBackground(DANGER);
        close.setForeground(Color.WHITE);
        close.setFocusPainted(false);
        close.setCursor(new Cursor(Cursor.HAND_CURSOR));
        close.addActionListener(e -> d.dispose());
        
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        btnPanel.setBackground(Color.WHITE);
        btnPanel.add(close);
        main.add(btnPanel, BorderLayout.SOUTH);
        
        d.add(main);
        d.setVisible(true);
        
        System.out.println("Dashboard opened successfully!");
        
    } catch (Exception ex) {
        System.err.println("ERROR in showAdminDashboard:");
        ex.printStackTrace();
        JOptionPane.showMessageDialog(this,
            "Error opening dashboard:\n" + ex.getMessage(),
            "Dashboard Error",
            JOptionPane.ERROR_MESSAGE);
    }
}

// STAT CARD - FIXED VERSION
private JPanel createStatCard(String label, String value, Color color) {
    JPanel card = new JPanel(new BorderLayout(10, 10));
    card.setBackground(color);
    card.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createLineBorder(color.darker(), 2),
        BorderFactory.createEmptyBorder(15, 15, 15, 15)
    ));
    
    JLabel lbl = new JLabel(label);
    lbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
    lbl.setForeground(Color.WHITE);
    lbl.setHorizontalAlignment(SwingConstants.CENTER);
    card.add(lbl, BorderLayout.NORTH);
    
    JLabel val = new JLabel(value);
    val.setFont(new Font("Segoe UI", Font.BOLD, 28));
    val.setForeground(Color.WHITE);
    val.setHorizontalAlignment(SwingConstants.CENTER);
    card.add(val, BorderLayout.CENTER);
    
    return card;
}

    // ALL STUDENTS - ADMIN
    private void showAllStudentsAdmin() {
        JDialog d = new JDialog(this, "👥 All Students", true);
        d.setSize(1200, 650);
        d.setLocationRelativeTo(this);
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        String[] cols = {"Roll", "Name", "Section", "Batch", "Total", "Present", "Absent", "%"};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        Collections.sort(students);
        for (Student s : students) {
            int tot = 0, pre = 0;
            for (List<AttendanceRecord> recs : attendanceData.values()) {
                for (AttendanceRecord r : recs) {
                    if (r.rollNo.equals(s.rollNo)) { tot++; if (r.present) pre++; }
                }
            }
            double pct = tot > 0 ? (pre * 100.0 / tot) : 0;
            model.addRow(new Object[]{s.rollNo, s.name, s.section, s.batch, tot, pre, tot - pre, String.format("%.1f%%", pct)});
        }
        JTable table = new JTable(model);
        table.setRowHeight(35);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        table.getTableHeader().setBackground(PRIMARY);
        table.getTableHeader().setForeground(Color.WHITE);
        main.add(new JScrollPane(table), BorderLayout.CENTER);
        JButton close = new JButton("✖️ Close");
        close.setBackground(DANGER);
        close.setForeground(Color.WHITE);
        close.addActionListener(e -> d.dispose());
        JPanel btnPanel = new JPanel(new FlowLayout());
        btnPanel.add(close);
        main.add(btnPanel, BorderLayout.SOUTH);
        d.add(main);
        d.setVisible(true);
    }

    // MANAGE TEACHERS - ADMIN
    private void manageTeachers() {
        JDialog d = new JDialog(this, "👨‍🏫 Teachers", true);
        d.setSize(600, 500);
        d.setLocationRelativeTo(this);
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        DefaultListModel<String> lm = new DefaultListModel<>();
        for (String t : teacherCredentials.keySet()) lm.addElement(t);
        JList<String> list = new JList<>(lm);
        list.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        main.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel btns = new JPanel(new FlowLayout());
        JButton add = new JButton("➕ Add");
        add.setBackground(SUCCESS);
        add.setForeground(Color.WHITE);
        add.addActionListener(e -> {
            JTextField name = new JTextField();
            JPasswordField pass = new JPasswordField();
            Object[] msg = {"Username:", name, "Password:", pass};
            if (JOptionPane.showConfirmDialog(d, msg, "Add Teacher", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                String usr = name.getText().trim();
                String pwd = new String(pass.getPassword());
                if (!usr.isEmpty() && !pwd.isEmpty() && !teacherCredentials.containsKey(usr)) {
                    teacherCredentials.put(usr, pwd);
                    lm.addElement(usr);
                    saveData();
                    JOptionPane.showMessageDialog(d, "✅ Added!");
                }
            }
        });
        JButton rem = new JButton("➖ Remove");
        rem.setBackground(DANGER);
        rem.setForeground(Color.WHITE);
        rem.addActionListener(e -> {
            String t = list.getSelectedValue();
            if (t != null && JOptionPane.showConfirmDialog(d, "Remove " + t + "?") == JOptionPane.YES_OPTION) {
                teacherCredentials.remove(t);
                lm.removeElement(t);
                saveData();
            }
        });
        JButton cls = new JButton("✖️ Close");
        cls.addActionListener(e -> d.dispose());
        btns.add(add);
        btns.add(rem);
        btns.add(cls);
        main.add(btns, BorderLayout.SOUTH);
        d.add(main);
        d.setVisible(true);
    }

    // ANALYTICS - ADMIN
    private void showAnalytics() {
        JDialog d = new JDialog(this, "📊 Analytics", true);
        d.setSize(900, 600);
        d.setLocationRelativeTo(this);
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        JTextArea report = new JTextArea();
        report.setFont(new Font("Consolas", Font.PLAIN, 13));
        report.setEditable(false);
        StringBuilder r = new StringBuilder();
        r.append("═══════════════════════════════════════════════\n");
        r.append("        COLLEGE ANALYTICS REPORT\n");
        r.append("═══════════════════════════════════════════════\n\n");
        r.append("📊 OVERALL STATISTICS:\n");
        r.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        r.append(String.format("Total Students: %d\n", students.size()));
        r.append(String.format("Total Teachers: %d\n", teacherCredentials.size()));
        r.append(String.format("Total Subjects: %d\n", subjects.size()));
        r.append(String.format("Total Sections: %d\n\n", sections.size()));
        r.append("📑 SECTION-WISE BREAKDOWN:\n");
        r.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        for (String sec : sections) {
            int count = 0;
            for (Student s : students) if (s.section.equals(sec)) count++;
            r.append(String.format("Section %s: %d students\n", sec, count));
        }
        r.append("\n📚 SUBJECT-WISE ATTENDANCE:\n");
        r.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        for (String sub : subjects) {
            List<AttendanceRecord> recs = attendanceData.get(sub);
            int tot = 0, pre = 0;
            if (recs != null) {
                for (AttendanceRecord rec : recs) { tot++; if (rec.present) pre++; }
            }
            double pct = tot > 0 ? (pre * 100.0 / tot) : 0;
            r.append(String.format("%-15s: %.1f%% (%d/%d)\n", sub, pct, pre, tot));
        }
        report.setText(r.toString());
        main.add(new JScrollPane(report), BorderLayout.CENTER);
        JButton close = new JButton("✖️ Close");
        close.setBackground(DANGER);
        close.setForeground(Color.WHITE);
        close.addActionListener(e -> d.dispose());
        JPanel btnPanel = new JPanel(new FlowLayout());
        btnPanel.add(close);
        main.add(btnPanel, BorderLayout.SOUTH);
        d.add(main);
        d.setVisible(true);
    }
   
    // GENERATE REPORTS - ADMIN
private void generateReports() {
    String[] options = {"Low Attendance", "Section Report", "Subject Report"};
    String choice = (String) JOptionPane.showInputDialog(this, "Select Report:", "Reports",
        JOptionPane.QUESTION_MESSAGE, null, options, options[0]);
    
    if (choice == null) return;
    
    if (choice.equals("Low Attendance")) {
        StringBuilder r = new StringBuilder("STUDENTS WITH LOW ATTENDANCE\n");
        r.append("(Below ").append(attendanceCriteria).append("% threshold)\n");
        r.append("="+ "=".repeat(50) + "\n\n");
        
        boolean foundAny = false;
        
        for (Student s : students) {
            int totalClasses = 0;
            int presentClasses = 0;
            
            // Check all subjects
            for (Map.Entry<String, List<AttendanceRecord>> entry : attendanceData.entrySet()) {
                String subject = entry.getKey();
                List<AttendanceRecord> records = entry.getValue();
                
                if (records != null) {
                    for (AttendanceRecord rec : records) {
                        if (rec != null && rec.rollNo != null && rec.rollNo.equals(s.rollNo)) {
                            totalClasses++;
                            if (rec.present) {
                                presentClasses++;
                            }
                        }
                    }
                }
            }
            
            if (totalClasses > 0) {
                double percentage = (presentClasses * 100.0) / totalClasses;
                
                if (percentage < attendanceCriteria) {
                    r.append(String.format("Roll No: %s\n", s.rollNo));
                    r.append(String.format("Name: %s\n", s.name));
                    r.append(String.format("Section: %s\n", s.section));
                    r.append(String.format("Attendance: %d/%d (%.1f%%)\n", 
                        presentClasses, totalClasses, percentage));
                    r.append("-".repeat(40) + "\n");
                    foundAny = true;
                }
            }
        }
        
        if (!foundAny) {
            r.append("\nNo students found with attendance below ").append(attendanceCriteria).append("%\n");
            r.append("Great! All students are meeting the attendance criteria.");
        }
        
        JTextArea ta = new JTextArea(r.toString());
        ta.setEditable(false);
        ta.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(ta);
        scrollPane.setPreferredSize(new Dimension(500, 400));
        JOptionPane.showMessageDialog(this, scrollPane, "Low Attendance Report", 
            JOptionPane.INFORMATION_MESSAGE);
    }
    else if (choice.equals("Section Report")) {
        generateSectionReport();
    }
    else if (choice.equals("Subject Report")) {
        generateSubjectReport();
    }
}

// Section-wise report
private void generateSectionReport() {
    String section = JOptionPane.showInputDialog(this, "Enter Section:");
    if (section == null || section.trim().isEmpty()) return;
    
    StringBuilder r = new StringBuilder("SECTION REPORT: " + section.toUpperCase() + "\n");
    r.append("=".repeat(50) + "\n\n");
    
    boolean foundAny = false;
    
    for (Student s : students) {
        if (s.section.equalsIgnoreCase(section)) {
            int totalClasses = 0;
            int presentClasses = 0;
            
            for (List<AttendanceRecord> records : attendanceData.values()) {
                if (records != null) {
                    for (AttendanceRecord rec : records) {
                        if (rec != null && rec.rollNo != null && rec.rollNo.equals(s.rollNo)) {
                            totalClasses++;
                            if (rec.present) presentClasses++;
                        }
                    }
                }
            }
            
            double percentage = totalClasses > 0 ? (presentClasses * 100.0 / totalClasses) : 0;
            
            r.append(String.format("%s - %s: %d/%d (%.1f%%)\n", 
                s.rollNo, s.name, presentClasses, totalClasses, percentage));
            foundAny = true;
        }
    }
    
    if (!foundAny) {
        r.append("No students found in section: ").append(section);
    }
    
    JTextArea ta = new JTextArea(r.toString());
    ta.setEditable(false);
    ta.setFont(new Font("Monospaced", Font.PLAIN, 12));
    JScrollPane scrollPane = new JScrollPane(ta);
    scrollPane.setPreferredSize(new Dimension(500, 400));
    JOptionPane.showMessageDialog(this, scrollPane, "Section Report", 
        JOptionPane.INFORMATION_MESSAGE);
}

// Subject-wise report
private void generateSubjectReport() {
    if (attendanceData.isEmpty()) {
        JOptionPane.showMessageDialog(this, "No attendance data available!", 
            "Error", JOptionPane.ERROR_MESSAGE);
        return;
    }
    
    String[] subjects = attendanceData.keySet().toArray(new String[0]);
    String subject = (String) JOptionPane.showInputDialog(this, "Select Subject:", "Subject Report",
        JOptionPane.QUESTION_MESSAGE, null, subjects, subjects[0]);
    
    if (subject == null) return;
    
    StringBuilder r = new StringBuilder("SUBJECT REPORT: " + subject + "\n");
    r.append("=".repeat(50) + "\n\n");
    
    List<AttendanceRecord> records = attendanceData.get(subject);
    
    if (records == null || records.isEmpty()) {
        r.append("No attendance records for this subject.");
    } else {
        Map<String, int[]> studentStats = new HashMap<>(); // rollNo -> [present, total]
        
        for (AttendanceRecord rec : records) {
            if (rec != null && rec.rollNo != null) {
                studentStats.putIfAbsent(rec.rollNo, new int[2]);
                int[] stats = studentStats.get(rec.rollNo);
                stats[1]++; // total
                if (rec.present) stats[0]++; // present
            }
        }
        
        for (Student s : students) {
            if (studentStats.containsKey(s.rollNo)) {
                int[] stats = studentStats.get(s.rollNo);
                double percentage = (stats[0] * 100.0) / stats[1];
                r.append(String.format("%s - %s [%s]: %d/%d (%.1f%%)\n", 
                    s.rollNo, s.name, s.section, stats[0], stats[1], percentage));
            }
        }
    }
    
    JTextArea ta = new JTextArea(r.toString());
    ta.setEditable(false);
    ta.setFont(new Font("Monospaced", Font.PLAIN, 12));
    JScrollPane scrollPane = new JScrollPane(ta);
    scrollPane.setPreferredSize(new Dimension(500, 400));
    JOptionPane.showMessageDialog(this, scrollPane, "Subject Report", 
        JOptionPane.INFORMATION_MESSAGE);
}

    // BATCH WISE STUDENTS
    private void showBatchWiseStudents() {
        JDialog d = new JDialog(this, "👥 Students by Batch", true);
        d.setSize(800, 650);
        d.setLocationRelativeTo(this);
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        Map<Integer, List<Student>> batchMap = new HashMap<>();
        for (Student s : students) {
            batchMap.computeIfAbsent(s.batch, k -> new ArrayList<>()).add(s);
        }
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(new Font("Segoe UI", Font.BOLD, 13));
        List<Integer> sortedBatches = new ArrayList<>(batchMap.keySet());
        Collections.sort(sortedBatches, Collections.reverseOrder());
        for (Integer batch : sortedBatches) {
            JPanel batchPanel = new JPanel(new BorderLayout());
            batchPanel.setBackground(Color.WHITE);
            String[] cols = {"Roll No", "Name", "Section", "Total", "Present", "Absent", "%"};
            DefaultTableModel model = new DefaultTableModel(cols, 0) {
                public boolean isCellEditable(int r, int c) { return false; }
            };
            List<Student> batchStudents = batchMap.get(batch);
            Collections.sort(batchStudents);
            for (Student s : batchStudents) {
                int total = 0, present = 0;
                for (String sub : subjects) {
                    List<AttendanceRecord> recs = attendanceData.get(sub);
                    if (recs != null) {
                        for (AttendanceRecord r : recs) {
                            if (r.rollNo.equals(s.rollNo)) {
                                total++;
                                if (r.present) present++;
                            }
                        }
                    }
                }
                double percentage = total > 0 ? present * 100.0 / total : 0;
                model.addRow(new Object[]{s.rollNo, s.name, s.section, total, present, total - present, String.format("%.1f%%", percentage)});
            }
            JTable table = new JTable(model);
            table.setRowHeight(35);
            table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
            table.getTableHeader().setBackground(PRIMARY);
            table.getTableHeader().setForeground(Color.WHITE);
            JScrollPane scroll = new JScrollPane(table);
            batchPanel.add(scroll, BorderLayout.CENTER);
            tabs.addTab("Batch " + batch + " (" + batchStudents.size() + ")", batchPanel);
        }
        main.add(tabs, BorderLayout.CENTER);
        JButton close = new JButton("✖️ Close");
        close.setFont(new Font("Segoe UI", Font.BOLD, 14));
        close.setBackground(DANGER);
        close.setForeground(Color.WHITE);
        close.setFocusPainted(false);
        close.setBorderPainted(false);
        close.setPreferredSize(new Dimension(120, 40));
        close.setCursor(new Cursor(Cursor.HAND_CURSOR));
        close.addActionListener(e -> d.dispose());
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        btnPanel.setBackground(Color.WHITE);
        btnPanel.add(close);
        main.add(btnPanel, BorderLayout.SOUTH);
        d.add(main);
        d.setVisible(true);
    }

    // ========== MANAGE STUDENTS  ==========

    private void showManageStudentsDialog() {
    try {
        System.out.println("=== Opening Manage Students Dialog ===");
        System.out.println("Current students count: " + students.size());
        System.out.println("Available sections: " + sections);
        
System.out.println("Cleaning duplicate students...");

Map<String, Student> uniqueStudents = new LinkedHashMap<>();
for (Student s : students) {
    if (s.section == null || s.section.trim().isEmpty()) {
        s.section = "UNKNOWN";
    }
    uniqueStudents.put(s.rollNo, s);
}

int before = students.size();
students.clear();
students.addAll(uniqueStudents.values());
studentsGlobal.clear();
studentsGlobal.addAll(uniqueStudents.values());

int removed = before - students.size();
if (removed > 0) {
    System.out.println("Removed " + removed + " duplicate students");
    saveData();
}
        JDialog d = new JDialog(this, "👥 Manage Students", true);
        d.setSize(650, 550);
        d.setLocationRelativeTo(this);
        d.setAlwaysOnTop(true);
        
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        
        JLabel infoLabel = new JLabel("Total Students: " + students.size());
        infoLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        infoLabel.setForeground(PRIMARY);
        main.add(infoLabel, BorderLayout.NORTH);
        
        Collections.sort(students);
        DefaultListModel<Student> lm = new DefaultListModel<>();
        for (Student s : students) lm.addElement(s);
        
        JList<Student> list = new JList<>(lm);
        list.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        list.setFixedCellHeight(35);
        main.add(new JScrollPane(list), BorderLayout.CENTER);
        
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
        btns.setBackground(Color.WHITE);
        
        JButton add = new JButton("➕ Add Student");
        add.setFont(new Font("Segoe UI", Font.BOLD, 13));
        add.setBackground(SUCCESS);
        add.setForeground(Color.WHITE);
        add.setFocusPainted(false);
        add.setBorderPainted(false);
        add.setPreferredSize(new Dimension(150, 40));
        add.setCursor(new Cursor(Cursor.HAND_CURSOR));
        add.addActionListener(e -> {
            System.out.println("\n=== Add Student Button Clicked ===");
            
            // Check if sections exist
            if (sections.isEmpty()) {
                System.err.println("ERROR: No sections available!");
                JOptionPane.showMessageDialog(d, 
                    "❌ No sections available!\nPlease add sections first using the 'Sections' button.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            try {
                // Create input fields
                JTextField nameField = new JTextField(20);
                JTextField rollField = new JTextField(20);
                JComboBox<String> secCombo = new JComboBox<>();
                
                // Populate section combo
                for (String sec : sections) {
                    secCombo.addItem(sec);
                }
                
                // Create input panel with better layout
                JPanel inputPanel = new JPanel(new GridBagLayout());
                inputPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
                GridBagConstraints gbc = new GridBagConstraints();
                gbc.fill = GridBagConstraints.HORIZONTAL;
                gbc.insets = new Insets(8, 8, 8, 8);
                
                // Name
                gbc.gridx = 0; gbc.gridy = 0;
                gbc.anchor = GridBagConstraints.EAST;
                JLabel nameLabel = new JLabel("Student Name: ");
                nameLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
                inputPanel.add(nameLabel, gbc);
                
                gbc.gridx = 1;
                gbc.weightx = 1.0;
                gbc.anchor = GridBagConstraints.WEST;
                inputPanel.add(nameField, gbc);
                
                // Roll Number
                gbc.gridx = 0; gbc.gridy = 1;
                gbc.weightx = 0;
                gbc.anchor = GridBagConstraints.EAST;
                JLabel rollLabel = new JLabel("Roll Number: ");
                rollLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
                inputPanel.add(rollLabel, gbc);
                
                gbc.gridx = 1;
                gbc.weightx = 1.0;
                gbc.anchor = GridBagConstraints.WEST;
                inputPanel.add(rollField, gbc);
                
                // Section
                gbc.gridx = 0; gbc.gridy = 2;
                gbc.weightx = 0;
                gbc.anchor = GridBagConstraints.EAST;
                JLabel secLabel = new JLabel("Section: ");
                secLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
                inputPanel.add(secLabel, gbc);
                
                gbc.gridx = 1;
                gbc.weightx = 1.0;
                gbc.anchor = GridBagConstraints.WEST;
                inputPanel.add(secCombo, gbc);
                
                System.out.println("Showing add student input dialog...");
                
                // Show dialog
                int result = JOptionPane.showConfirmDialog(
                    d, 
                    inputPanel, 
                    "Add New Student", 
                    JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE
                );
                
                System.out.println("Dialog result: " + (result == JOptionPane.OK_OPTION ? "OK" : "CANCEL"));
                
                if (result == JOptionPane.OK_OPTION) {
                    String name = nameField.getText().trim();
                    String roll = rollField.getText().trim().toUpperCase();
                    String section = (String) secCombo.getSelectedItem();
                    
                    System.out.println("Input received:");
                    System.out.println("  Name: '" + name + "'");
                    System.out.println("  Roll: '" + roll + "'");
                    System.out.println("  Section: '" + section + "'");
                    
                    // Validation
                    if (name.isEmpty()) {
                        System.err.println("ERROR: Name is empty!");
                        JOptionPane.showMessageDialog(d, 
                            "❌ Please enter student name!",
                            "Validation Error",
                            JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    
                    if (roll.isEmpty()) {
                        System.err.println("ERROR: Roll number is empty!");
                        JOptionPane.showMessageDialog(d, 
                            "❌ Please enter roll number!",
                            "Validation Error",
                            JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    
                    if (section == null || section.isEmpty()) {
                        System.err.println("ERROR: Section not selected!");
                        JOptionPane.showMessageDialog(d, 
                            "❌ Please select a section!",
                            "Validation Error",
                            JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    
                    // Check for duplicate roll number
                    boolean exists = false;
                    for (Student st : students) {
                        if (st.rollNo.equalsIgnoreCase(roll)) {
                            exists = true;
                            break;
                        }
                    }
                    
                    if (exists) {
                        System.err.println("ERROR: Duplicate roll number: " + roll);
                        JOptionPane.showMessageDialog(d, 
                            "❌ Roll number '" + roll + "' already exists!\nPlease use a different roll number.",
                            "Duplicate Entry",
                            JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    
                    // Create new student
                    System.out.println("Creating new student...");
                    Student newStudent = new Student(name, roll, section);
                    System.out.println("Student object created: " + newStudent);
                    
                    // Add to lists
                    students.add(newStudent);
                    studentsGlobal.add(newStudent);
                    System.out.println("Added to students list. New count: " + students.size());
                    
                    // Add student credentials (roll number as username, roll+"123" as password)
                    String password = roll.toLowerCase() + "123";
                    studentCredentials.put(roll.toLowerCase(), password);
                    System.out.println("Credentials added: " + roll.toLowerCase() + " / " + password);
                    
                    // Update list display
                    Collections.sort(students);
                    lm.clear();
                    for (Student st : students) {
                        lm.addElement(st);
                    }
                    System.out.println("List model updated with " + lm.getSize() + " students");
                    
                    // Update info label
                    infoLabel.setText("Total Students: " + students.size());
                    
                    // Save data
                    System.out.println("Saving data...");
                    saveData();
                    System.out.println("Data saved successfully!");
                    
                    // Show success message
                    JOptionPane.showMessageDialog(d, 
                        "✅ Student Added Successfully!\n\n" +
                        "Name: " + name + "\n" +
                        "Roll Number: " + roll + "\n" +
                        "Section: " + section + "\n\n" +
                        "Student Login Credentials:\n" +
                        "Username: " + roll.toLowerCase() + "\n" +
                        "Password: " + password + "\n\n" +
                        "Note: Student can login using these credentials.",
                        "Success", 
                        JOptionPane.INFORMATION_MESSAGE);
                    
                    // Refresh table if current section matches
                    if (selectedSection != null && selectedSection.equals(section)) {
                        System.out.println("Refreshing attendance table for section " + selectedSection);
                        loadAttendanceForSubject();
                    }
                    
                    System.out.println("=== Student Added Successfully ===\n");
                }
                
            } catch (Exception ex) {
                System.err.println("EXCEPTION in Add Student: " + ex.getMessage());
                ex.printStackTrace();
                JOptionPane.showMessageDialog(d, 
                    "❌ Error adding student:\n" + ex.getMessage() + "\n\nPlease try again.",
                    "Error", 
                    JOptionPane.ERROR_MESSAGE);
            }
        });
        
        JButton rem = new JButton("➖ Remove");
        rem.setFont(new Font("Segoe UI", Font.BOLD, 13));
        rem.setBackground(DANGER);
        rem.setForeground(Color.WHITE);
        rem.setFocusPainted(false);
        rem.setBorderPainted(false);
        rem.setPreferredSize(new Dimension(120, 40));
        rem.setCursor(new Cursor(Cursor.HAND_CURSOR));
        rem.addActionListener(e -> {
            Student s = list.getSelectedValue();
            if (s != null) {
                int confirm = JOptionPane.showConfirmDialog(d, 
                    "Are you sure you want to remove this student?\n\n" +
                    "Name: " + s.name + "\n" +
                    "Roll: " + s.rollNo + "\n" +
                    "Section: " + s.section + "\n\n" +
                    "This will also remove all attendance records for this student.", 
                    "Confirm Removal", 
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE);
                
                if (confirm == JOptionPane.YES_OPTION) {
                    System.out.println("Removing student: " + s.rollNo);
                    students.remove(s);
                    studentsGlobal.remove(s);
                    studentCredentials.remove(s.rollNo.toLowerCase());
                    lm.removeElement(s);
                    infoLabel.setText("Total Students: " + students.size());
                    saveData();
                    JOptionPane.showMessageDialog(d, "✅ Student removed successfully!");
                    loadAttendanceForSubject();
                    System.out.println("Student removed: " + s.rollNo);
                }
            } else {
                JOptionPane.showMessageDialog(d, 
                    "⚠ Please select a student from the list first!",
                    "No Selection",
                    JOptionPane.WARNING_MESSAGE);
            }
        });
        
        JButton cls = new JButton("✖ Close");
        cls.setFont(new Font("Segoe UI", Font.BOLD, 13));
        cls.setBackground(new Color(107, 114, 128));
        cls.setForeground(Color.WHITE);
        cls.setFocusPainted(false);
        cls.setBorderPainted(false);
        cls.setPreferredSize(new Dimension(120, 40));
        cls.setCursor(new Cursor(Cursor.HAND_CURSOR));
        cls.addActionListener(e -> {
            System.out.println("Closing manage students dialog");
            d.dispose();
        });
        
        btns.add(add);
        btns.add(rem);
        btns.add(cls);
        main.add(btns, BorderLayout.SOUTH);
        
        d.add(main);
        d.setVisible(true);
        
        System.out.println("=== Manage Students Dialog Closed ===");
        
    } catch (Exception ex) {
        System.err.println("CRITICAL ERROR in showManageStudentsDialog:");
        ex.printStackTrace();
        JOptionPane.showMessageDialog(
            this,
            "Error: " + ex.getMessage(),
            "Error",
            JOptionPane.ERROR_MESSAGE
        );
    }
}
    // LECTURE SCHEDULE
    private void manageLectureSchedule() {
        JDialog d = new JDialog(this, "📅 Schedule", true);
        d.setSize(750, 550);
        d.setLocationRelativeTo(this);
        JPanel main = new JPanel(new BorderLayout(10, 10));
        main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        main.setBackground(Color.WHITE);
        String[] cols = {"Subject", "Lecture #", "Start", "End"};
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(model);
        table.setRowHeight(35);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        table.getTableHeader().setBackground(PRIMARY);
        table.getTableHeader().setForeground(Color.WHITE);
        for (Map.Entry<String, List<LectureSchedule>> entry : lectureSchedules.entrySet()) {
            for (LectureSchedule ls : entry.getValue()) {
                model.addRow(new Object[]{ls.subject, ls.lectureNumber, ls.startTime, ls.endTime});
            }
        }
        JScrollPane scroll = new JScrollPane(table);
        main.add(scroll, BorderLayout.CENTER);
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
        btnPanel.setBackground(Color.WHITE);
        JButton add = new JButton("➕ Add");
        add.setBackground(SUCCESS);
        add.setForeground(Color.WHITE);
        add.addActionListener(e -> {
            JComboBox<String> subCombo = new JComboBox<>(subjects.toArray(new String[0]));
            JTextField lectureNum = new JTextField("1");
            JTextField startTime = new JTextField("09:00");
            JTextField endTime = new JTextField("10:00");
            Object[] msg = {"Subject:", subCombo, "Lecture #:", lectureNum, "Start:", startTime, "End:", endTime};
            if (JOptionPane.showConfirmDialog(d, msg, "Add", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                try {
                    String sub = (String) subCombo.getSelectedItem();
                    int num = Integer.parseInt(lectureNum.getText().trim());
                    LectureSchedule ls = new LectureSchedule(sub, startTime.getText().trim(), endTime.getText().trim(), num);
                    lectureSchedules.computeIfAbsent(sub, k -> new ArrayList<>()).add(ls);
                    model.addRow(new Object[]{sub, num, ls.startTime, ls.endTime});
                    saveData();
                    JOptionPane.showMessageDialog(d, "✅ Added!");
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(d, "❌ Invalid!");
                }
            }
        });
        JButton remove = new JButton("➖ Remove");
        remove.setBackground(DANGER);
        remove.setForeground(Color.WHITE);
        remove.addActionListener(e -> {
            int row = table.getSelectedRow();
            if (row >= 0) {
                String sub = (String) model.getValueAt(row, 0);
                int lectureNum = (Integer) model.getValueAt(row, 1);
                List<LectureSchedule> schedules = lectureSchedules.get(sub);
                if (schedules != null) {
                    schedules.removeIf(ls -> ls.lectureNumber == lectureNum);
                    if (schedules.isEmpty()) lectureSchedules.remove(sub);
                }
                model.removeRow(row);
                saveData();
                JOptionPane.showMessageDialog(d, "✅ Removed!");
            }
        });
        JButton close = new JButton("✖️ Close");
        close.addActionListener(e -> d.dispose());
        btnPanel.add(add);
        btnPanel.add(remove);
        btnPanel.add(close);
        main.add(btnPanel, BorderLayout.SOUTH);
        d.add(main);
        d.setVisible(true);
    }

    // SCANNER SESSION
    private void startScannerSession() {
        String sub = (String) subjectComboBox.getSelectedItem();
        if (sub == null) return;
        JTextField cls = new JTextField();
        JTextField dur = new JTextField("5");
        Object[] msg = {"Class:", cls, "Duration (min):", dur};
        if (JOptionPane.showConfirmDialog(this, msg, "Scanner", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
            try {
                long d = Long.parseLong(dur.getText().trim());
                if (d > 0 && d <= 60) {
                    String key = currentUser + "_" + sub + "_" + selectedSection + "_" + cls.getText().trim();
                    activeScannerSessions.put(key, new ScannerSession(currentUser, sub, cls.getText().trim(), selectedSection, d));
                    JOptionPane.showMessageDialog(this, "✅ Scanner Started!");
                }
            } catch (Exception ignored) {}
        }
    }

    // ========== 1. ADMIN MESSAGES - SEND TO ALL ==========
private void showAdminMessagesDialog() {
    JDialog d = new JDialog(this, "📨 Admin Messages", true);
    d.setSize(800, 600);
    d.setLocationRelativeTo(this);
    
    JPanel main = new JPanel(new BorderLayout(15, 15));
    main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    main.setBackground(Color.WHITE);
    
    // Title
    JLabel title = new JLabel("📨 Send Message to All", SwingConstants.CENTER);
    title.setFont(new Font("Segoe UI", Font.BOLD, 22));
    title.setForeground(PRIMARY);
    main.add(title, BorderLayout.NORTH);
    
    // Form Panel
    JPanel formPanel = new JPanel(new GridBagLayout());
    formPanel.setBackground(Color.WHITE);
    GridBagConstraints gbc = new GridBagConstraints();
    gbc.fill = GridBagConstraints.HORIZONTAL;
    gbc.insets = new Insets(10, 10, 10, 10);
    
    // Recipient Type
    gbc.gridx = 0; gbc.gridy = 0;
    JLabel recipientLabel = new JLabel("📬 Send To:");
    recipientLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
    formPanel.add(recipientLabel, gbc);
    
    gbc.gridx = 1;
    String[] recipientTypes = {"All Users", "All Students", "All Teachers", "Specific User"};
    JComboBox<String> recipientCombo = new JComboBox<>(recipientTypes);
    recipientCombo.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    formPanel.add(recipientCombo, gbc);
    
    // Specific User Field (hidden by default)
    gbc.gridx = 0; gbc.gridy = 1;
    JLabel userLabel = new JLabel("👤 Username:");
    userLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
    userLabel.setVisible(false);
    formPanel.add(userLabel, gbc);
    
    gbc.gridx = 1;
    JTextField userField = new JTextField(20);
    userField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    userField.setVisible(false);
    formPanel.add(userField, gbc);
    
    // Show/hide specific user field
    recipientCombo.addActionListener(e -> {
        boolean isSpecific = recipientCombo.getSelectedItem().equals("Specific User");
        userLabel.setVisible(isSpecific);
        userField.setVisible(isSpecific);
        d.revalidate();
    });
    
    // Subject
    gbc.gridx = 0; gbc.gridy = 2;
    JLabel subjectLabel = new JLabel("📝 Subject:");
    subjectLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
    formPanel.add(subjectLabel, gbc);
    
    gbc.gridx = 1;
    JTextField subjectField = new JTextField(20);
    subjectField.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    formPanel.add(subjectField, gbc);
    
    // Message
    gbc.gridx = 0; gbc.gridy = 3;
    JLabel msgLabel = new JLabel("💬 Message:");
    msgLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
    formPanel.add(msgLabel, gbc);
    
    gbc.gridx = 1;
    gbc.gridheight = 3;
    JTextArea msgArea = new JTextArea(8, 20);
    msgArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    msgArea.setLineWrap(true);
    msgArea.setWrapStyleWord(true);
    JScrollPane scrollPane = new JScrollPane(msgArea);
    formPanel.add(scrollPane, gbc);
    
    main.add(formPanel, BorderLayout.CENTER);
    
    // Buttons
    JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
    btnPanel.setBackground(Color.WHITE);
    
    JButton sendBtn = new JButton("📤 Send Message");
    sendBtn.setFont(new Font("Segoe UI", Font.BOLD, 15));
    sendBtn.setBackground(SUCCESS);
    sendBtn.setForeground(Color.WHITE);
    sendBtn.setFocusPainted(false);
    sendBtn.setPreferredSize(new Dimension(180, 45));
    
    sendBtn.addActionListener(e -> {
        String recipientType = (String) recipientCombo.getSelectedItem();
        String subject = subjectField.getText().trim();
        String messageText = msgArea.getText().trim();
        
        if (subject.isEmpty() || messageText.isEmpty()) {
            JOptionPane.showMessageDialog(d, "⚠️ Please fill in subject and message!", 
                "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        int sentCount = 0;
        
        if (recipientType.equals("All Users")) {
            // Send to all students
            for (Student s : students) {
                messages.computeIfAbsent(s.name, k -> new ArrayList<>())
                    .add(new Message("Admin", s.name, subject, messageText));
                sentCount++;
            }
            // Send to all teachers
            for (String teacher : teacherCredentials.keySet()) {
                messages.computeIfAbsent(teacher, k -> new ArrayList<>())
                    .add(new Message("Admin", teacher, subject, messageText));
                sentCount++;
            }
        } 
        else if (recipientType.equals("All Students")) {
            for (Student s : students) {
                messages.computeIfAbsent(s.name, k -> new ArrayList<>())
                    .add(new Message("Admin", s.name, subject, messageText));
                sentCount++;
            }
        } 
        else if (recipientType.equals("All Teachers")) {
            for (String teacher : teacherCredentials.keySet()) {
                messages.computeIfAbsent(teacher, k -> new ArrayList<>())
                    .add(new Message("Admin", teacher, subject, messageText));
                sentCount++;
            }
        } 
        else if (recipientType.equals("Specific User")) {
            String username = userField.getText().trim();
            if (username.isEmpty()) {
                JOptionPane.showMessageDialog(d, "⚠️ Please enter username!", 
                    "Warning", JOptionPane.WARNING_MESSAGE);
                return;
            }
            messages.computeIfAbsent(username, k -> new ArrayList<>())
                .add(new Message("Admin", username, subject, messageText));
            sentCount = 1;
        }
        
        saveData();
        JOptionPane.showMessageDialog(d, 
            "✅ Message sent successfully to " + sentCount + " user(s)!",
            "Success", JOptionPane.INFORMATION_MESSAGE);
        
        // Clear fields
        subjectField.setText("");
        msgArea.setText("");
    });
    
    JButton viewBtn = new JButton("📥 View Sent");
    viewBtn.setFont(new Font("Segoe UI", Font.BOLD, 15));
    viewBtn.setBackground(INFO);
    viewBtn.setForeground(Color.WHITE);
    viewBtn.setFocusPainted(false);
    viewBtn.setPreferredSize(new Dimension(160, 45));
    viewBtn.addActionListener(e -> showAdminInbox());
    
    JButton closeBtn = new JButton("✖️ Close");
    closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 15));
    closeBtn.setBackground(DANGER);
    closeBtn.setForeground(Color.WHITE);
    closeBtn.setFocusPainted(false);
    closeBtn.setPreferredSize(new Dimension(120, 45));
    closeBtn.addActionListener(e -> d.dispose());
    
    btnPanel.add(sendBtn);
    btnPanel.add(viewBtn);
    btnPanel.add(closeBtn);
    main.add(btnPanel, BorderLayout.SOUTH);
    
    d.add(main);
    d.setVisible(true);
}

// ========== 2. ADMIN INBOX ==========
private void showAdminInbox() {
    JDialog d = new JDialog(this, "📥 Sent Messages", true);
    d.setSize(900, 500);
    d.setLocationRelativeTo(this);
    
    JPanel main = new JPanel(new BorderLayout(10, 10));
    main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    main.setBackground(Color.WHITE);
    
    String[] cols = {"To", "Subject", "Message", "Time"};
    DefaultTableModel model = new DefaultTableModel(cols, 0) {
        @Override
        public boolean isCellEditable(int r, int c) { return false; }
    };
    
    // Collect all messages sent by admin
    for (Map.Entry<String, List<Message>> entry : messages.entrySet()) {
        for (Message msg : entry.getValue()) {
            if (msg.from.equals("Admin")) {
                model.addRow(new Object[]{
                    msg.to,
                    msg.subject,
                    msg.message,
                    msg.timestamp
                });
            }
        }
    }
    
    JTable table = new JTable(model);
    table.setRowHeight(35);
    table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
    table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 14));
    table.getTableHeader().setBackground(PRIMARY);
    table.getTableHeader().setForeground(Color.WHITE);
    
    main.add(new JScrollPane(table), BorderLayout.CENTER);
    
    JButton closeBtn = new JButton("✖️ Close");
    closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
    closeBtn.setBackground(DANGER);
    closeBtn.setForeground(Color.WHITE);
    closeBtn.setFocusPainted(false);
    closeBtn.addActionListener(e -> d.dispose());
    
    JPanel btnPanel = new JPanel(new FlowLayout());
    btnPanel.add(closeBtn);
    main.add(btnPanel, BorderLayout.SOUTH);
    
    d.add(main);
    d.setVisible(true);
}

// ========== 3. ADMIN SETTINGS ==========
private void showAdminSettings() {
    JDialog d = new JDialog(this, "⚙️ Admin Settings", true);
    d.setSize(600, 450);
    d.setLocationRelativeTo(this);
    
    JPanel main = new JPanel(new BorderLayout(15, 15));
    main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    main.setBackground(Color.WHITE);
    
    // Title
    JLabel title = new JLabel("⚙️ System Settings", SwingConstants.CENTER);
    title.setFont(new Font("Segoe UI", Font.BOLD, 22));
    title.setForeground(PRIMARY);
    main.add(title, BorderLayout.NORTH);
    
    // Settings Panel
    JPanel settingsPanel = new JPanel(new GridLayout(4, 1, 10, 15));
    settingsPanel.setBackground(Color.WHITE);
    settingsPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    
    // 1. Set Attendance Criteria
    JButton criteriaBtn = createSettingButton(
        "📊 Set Attendance Criteria",
        "Current: " + String.format("%.1f%%", attendanceCriteria),
        PRIMARY
    );
    criteriaBtn.addActionListener(e -> {
        String input = JOptionPane.showInputDialog(d, 
            "Enter Attendance Criteria (0-100):",
            attendanceCriteria);
        
        if (input != null) {
            try {
                double value = Double.parseDouble(input.trim());
                if (value >= 0 && value <= 100) {
                    attendanceCriteria = attendanceCriteriaGlobal = value;
                    saveData();
                    JOptionPane.showMessageDialog(d, 
                        "✅ Criteria updated to " + value + "%!");
                    d.dispose();
                    showAdminSettings(); // Refresh
                } else {
                    JOptionPane.showMessageDialog(d, "⚠️ Value must be between 0-100!");
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(d, "❌ Invalid number!");
            }
        }
    });
    
    // 2. Manage Subjects
    JButton subjectsBtn = createSettingButton(
        "📚 Manage Subjects",
        "Add/Remove subjects",
        SUCCESS
    );
    subjectsBtn.addActionListener(e -> manageSubjectsAndSections());    
    // 3. Manage Sections
    JButton sectionsBtn = createSettingButton(
        "📑 Manage Sections",
        "Add/Remove sections",
        WARNING
    );
    sectionsBtn.addActionListener(e -> showSettings());
    
    // 4. Backup Data
    JButton backupBtn = createSettingButton(
        "💾 Backup Data",
        "Export system data",
        INFO
    );
    backupBtn.addActionListener(e -> {
        saveData();
        JOptionPane.showMessageDialog(d, 
            "✅ Data backed up successfully!\nLocation: " + DATA_FILE);
    });
    
    settingsPanel.add(criteriaBtn);
    settingsPanel.add(subjectsBtn);
    settingsPanel.add(sectionsBtn);
    settingsPanel.add(backupBtn);
    main.add(settingsPanel, BorderLayout.CENTER);
    // Close Button
    JButton closeBtn = new JButton("✖️ Close");
    closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 15));
    closeBtn.setBackground(DANGER);
    closeBtn.setForeground(Color.WHITE);
    closeBtn.setFocusPainted(false);
    closeBtn.addActionListener(e -> d.dispose());
    
    JPanel btnPanel = new JPanel(new FlowLayout());
    btnPanel.add(closeBtn);
    main.add(btnPanel, BorderLayout.SOUTH);
    
    d.add(main);
    d.setVisible(true);
}
private JButton createSettingButton(String mainText, String subText, Color color) {
    JButton btn = new JButton("<html><div style='text-align: center;'>" +
                              "<b>" + mainText + "</b><br>" +
                              "<small style='color: gray;'>" + subText + "</small></div></html>");
    btn.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    btn.setBackground(color);
    btn.setForeground(Color.WHITE);
    btn.setFocusPainted(false);
    btn.setBorderPainted(false);
    btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
    
    btn.addMouseListener(new java.awt.event.MouseAdapter() {
        public void mouseEntered(java.awt.event.MouseEvent evt) {
            btn.setBackground(color.darker());
        }
        public void mouseExited(java.awt.event.MouseEvent evt) {
            btn.setBackground(color);
        }
    });
    
    return btn;
}
    // ALL STUDENT DATA
    private void showAllStudentData() {
        JDialog d = new JDialog(this, "📊 All Data", true);
        d.setSize(900, 600);
        d.setLocationRelativeTo(this);
        String[] cols = new String[4 + subjects.size()];
        cols[0] = "Roll";
        cols[1] = "Name";
        cols[2] = "Section";
        cols[3] = "Overall";
        for (int i = 0; i < subjects.size(); i++) cols[4 + i] = subjects.get(i);
        DefaultTableModel m = new DefaultTableModel(cols, 0);
        Collections.sort(students);
        for (Student s : students) {
            Object[] row = new Object[cols.length];
            row[0] = s.rollNo;
            row[1] = s.name;
            row[2] = s.section;
            int tot = 0, pre = 0;
            for (String sub : subjects) {
                List<AttendanceRecord> recs = attendanceData.get(sub);
                if (recs != null) for (AttendanceRecord r : recs)
                    if (r.rollNo.equals(s.rollNo)) { tot++; if (r.present) pre++; }
            }
            row[3] = String.format("%.1f%%", tot > 0 ? pre * 100.0 / tot : 0);
            int idx = 4;
            for (String sub : subjects) {
                List<AttendanceRecord> recs = attendanceData.get(sub);
                int st = 0, sp = 0;
                if (recs != null) for (AttendanceRecord r : recs)
                    if (r.rollNo.equals(s.rollNo)) { st++; if (r.present) sp++; }
                row[idx++] = String.format("%.1f%%", st > 0 ? sp * 100.0 / st : 0);
            }
            m.addRow(row);
        }
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JScrollPane(new JTable(m)), BorderLayout.CENTER);
        JButton close = new JButton("Close");
        close.addActionListener(e -> d.dispose());
        p.add(close, BorderLayout.SOUTH);
        d.add(p);
        d.setVisible(true);
    }

    // CENTER PANEL
    private JPanel createCenterPanel() {
        JPanel c = new JPanel(new BorderLayout());
        c.setBackground(BG_LIGHT);
        String[] cols = userType.equals("teacher") ?
            new String[]{"Select", "Date", "Roll", "Name", "Section", "Status"} :
            new String[]{"Date", "Roll", "Subject", "Status"};
        model = new DefaultTableModel(cols, 0) {
            public Class<?> getColumnClass(int i) {
                return (userType.equals("teacher") && i == 0) ? Boolean.class : String.class;
            }
            public boolean isCellEditable(int r, int c) {
                return userType.equals("teacher") && c == 0;
            }
        };
        table = new JTable(model);
        table.setRowHeight(45);
        table.getTableHeader().setBackground(PRIMARY);
        table.getTableHeader().setForeground(Color.WHITE);
        if (userType.equals("teacher")) {
            table.getColumn("Select").setMaxWidth(60);
            table.getColumn("Status").setCellRenderer(new StatusRenderer());
        } else {
            table.getColumn("Status").setCellRenderer(new StatusRenderer());
        }
        c.add(new JScrollPane(table), BorderLayout.CENTER);
        return c;
    }

    // BOTTOM PANEL
    private JPanel createBottomPanel() {
        JPanel b = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        b.setBackground(BG_LIGHT);
        if (userType.equals("teacher")) {
            addBigButton(b, "☑️ Select All", INFO, e -> selectAllRows(true));
            addBigButton(b, "⬜ Deselect", new Color(107, 114, 128), e -> selectAllRows(false));
            addBigButton(b, "✅ Present", SUCCESS, e -> markSelectedAttendance(true));
            addBigButton(b, "❌ Absent", DANGER, e -> markSelectedAttendance(false));
            addBigButton(b, "📨 Message", new Color(236, 72, 153), e -> sendMessage()); // ✅ ADD THIS
            addBigButton(b, "📥 Inbox", new Color(139, 92, 246), e -> showTeacherInbox()); // ✅ ADD THIS
        
        } else if(userType.equals("admin")) {
            addBigButton(b, "👥 Manage Students", PRIMARY, e -> showManageStudentsDialog());
            addBigButton(b, "📅 Schedule", WARNING, e -> manageLectureSchedule());
            // addBigButton(b, "🎥 Scanner", SUCCESS, e -> startScannerSession());
            addBigButton(b, "📨 Messages", INFO, e -> showAdminMessagesDialog());
            addBigButton(b, "⚙️ Settings", new Color(139, 92, 246), e -> showAdminSettings());
             
        }else {
            addBigButton(b, "📊 Report", PRIMARY, e -> showStudentReport());
            addBigButton(b, "🔔 Alerts", WARNING, e -> checkNotifications());
            addBigButton(b, "📱 Scan", SUCCESS, e -> scanAttendance());
            addBigButton(b, "🧮 Calculator", new Color(139, 92, 246), e -> showStudentAITool());
            addBigButton(b, "📨 Message", INFO, e -> sendMessage());
            addBigButton(b, "📬 Inbox", new Color(249, 115, 22), e -> showStudentInbox()); // NEW BUTTON

        }
        return b;
    }

    private void addBigButton(JPanel p, String t, Color c, ActionListener a) {
        JButton b = new JButton(t);
        b.setFont(new Font("Segoe UI", Font.BOLD, 14));
        b.setBackground(c);
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setPreferredSize(new Dimension(180, 42));
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.addActionListener(a);
        p.add(b);
    }

    // SCAN ATTENDANCE - STUDENT
    private void scanAttendance() {
        List<String> active = new ArrayList<>();
        for (Map.Entry<String, ScannerSession> e : activeScannerSessions.entrySet())
            if (e.getValue().isActive()) active.add(e.getKey());
        if (active.isEmpty()) { JOptionPane.showMessageDialog(this, "No active session!"); return; }
        String sel = (String) JOptionPane.showInputDialog(this, "Select:", "Scan",
            JOptionPane.QUESTION_MESSAGE, null, active.toArray(), active.get(0));
        if (sel != null) {
            ScannerSession s = activeScannerSessions.get(sel);
            if (s != null && s.isActive()) {
                JTextField roll = new JTextField();
                JTextField qr = new JTextField();
                Object[] msg = {"Roll:", roll, "QR:", qr};
                if (JOptionPane.showConfirmDialog(this, msg, "Scan", JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION) {
                    if (qr.getText().equals(s.qrCode) && !s.scannedRollNumbers.contains(roll.getText())) {
                        for (Student st : students) {
                            if (st.rollNo.equals(roll.getText())) {
                                s.scannedRollNumbers.add(roll.getText());
                                attendanceData.get(s.subject).add(new AttendanceRecord(
                                    new SimpleDateFormat("dd-MM-yyyy").format(new Date()), st.name, st.rollNo, st.section, true));
                                saveData();
                                loadStudentAttendance();
                                JOptionPane.showMessageDialog(this, "✅ Success!");
                                return;
                            }
                        }
                    }
                    JOptionPane.showMessageDialog(this, "❌ Invalid!");
                }
            }
        }
    }

    // SELECT ALL ROWS
    private void selectAllRows(boolean sel) {
        for (int i = 0; i < model.getRowCount(); i++) model.setValueAt(sel, i, 0);
    }

    // MARK ATTENDANCE
private void markSelectedAttendance(boolean present) {
    String sub = (String) subjectComboBox.getSelectedItem();
    if (sub == null) {
        JOptionPane.showMessageDialog(this, "⚠ Please select a subject!");
        return;
    }
        List<Integer> rows = new ArrayList<>();
    for (int i = 0; i < model.getRowCount(); i++) {
        if (model.getValueAt(i, 0) instanceof Boolean && (Boolean) model.getValueAt(i, 0)) {
            rows.add(i);
        }
    }
    
    if (rows.isEmpty()) {
        JOptionPane.showMessageDialog(this, "⚠ Please select at least one student!");
        return;
    }
    
    // Get date
    String date = dateField.getText().trim().isEmpty() || !isValidDate(dateField.getText().trim()) ?
        new SimpleDateFormat("dd-MM-yyyy").format(new Date()) : dateField.getText().trim();
    
    int markedCount = 0;
    int duplicateCount = 0;
    
    List<AttendanceRecord> subjectRecords = attendanceData.get(sub);
    if (subjectRecords == null) {
        subjectRecords = new ArrayList<>();
        attendanceData.put(sub, subjectRecords);
    }
    
    for (int r : rows) {
        String rollNo = String.valueOf(model.getValueAt(r, 2));
        String studentName = String.valueOf(model.getValueAt(r, 3));
        String section = String.valueOf(model.getValueAt(r, 4));
        
        // CHECK IF ALREADY EXISTS
        boolean alreadyExists = false;
        AttendanceRecord existingRecord = null;
        
        for (AttendanceRecord record : subjectRecords) {
            if (record.rollNo.equals(rollNo) && record.date.equals(date)) {
                alreadyExists = true;
                existingRecord = record;
                break;
            }
        }
        
        if (alreadyExists) {
            existingRecord.present = present;
            duplicateCount++;
            System.out.println("Updated existing record for: " + rollNo + " on " + date);
        } else {
            AttendanceRecord newRecord = new AttendanceRecord(date, studentName, rollNo, section, present);
            subjectRecords.add(newRecord);
            markedCount++;
            System.out.println("Added new record for: " + rollNo + " on " + date);
        }
        
        model.setValueAt(false, r, 0);
    }
    
    saveData();
    loadAttendanceForSubject();
    
    // Show detailed message
    StringBuilder message = new StringBuilder();
    message.append("✅ Attendance Marked!\n\n");
    if (markedCount > 0) {
        message.append("New entries: ").append(markedCount).append("\n");
    }
    if (duplicateCount > 0) {
        message.append("Updated entries: ").append(duplicateCount).append("\n");
    }
    message.append("\nDate: ").append(date);
    message.append("\nStatus: ").append(present ? "Present" : "Absent");
    
    JOptionPane.showMessageDialog(this, message.toString());
}

    private void loadAttendanceForSubject() {
        System.out.println("loadAttendanceForSubject() called");
        
        if (subjectComboBox == null) {
            System.err.println("ERROR: subjectComboBox is null!");
            return;
        }
        
        if (model == null) {
            System.err.println("ERROR: model is null!");
            return;
        }
        
        model.setRowCount(0);
        String sub = (String) subjectComboBox.getSelectedItem();
        
        if (sub == null) {
            System.err.println("ERROR: No subject selected!");
            return;
        }
        
        System.out.println("Loading attendance - Subject: " + sub + ", Section: " + selectedSection + ", Date: " + selectedDate);
        
        Collections.sort(students);
        List<AttendanceRecord> recs = attendanceData.get(sub);
        
        if (selectedDate == null) {
    System.out.println("Showing all attendance (no date filter)");
    
    // Create set of students who have ANY attendance record
    Set<String> studentsWithAttendance = new HashSet<>();
    if (recs != null) {
        for (AttendanceRecord r : recs) {
            if (selectedSection == null || r.section.equals(selectedSection)) {
                studentsWithAttendance.add(r.rollNo);
            }
        }
    }
    
    // First: Add students WITHOUT any attendance (for marking)
    for (Student s : students) {
        if (selectedSection == null || s.section.equals(selectedSection)) {
            if (!studentsWithAttendance.contains(s.rollNo)) {
                model.addRow(new Object[]{false, "", s.rollNo, s.name, s.section, "Not Marked"});
            }
        }
    }
    if (recs != null) {
        System.out.println("Adding " + recs.size() + " attendance records");
        for (AttendanceRecord r : recs) {
            if (selectedSection == null || r.section.equals(selectedSection)) {
                model.addRow(new Object[]{false, r.date, r.rollNo, r.studentName, r.section, 
                                         r.present ? "Present" : "Absent"});
            }
        }
    }
}else {
            System.out.println("Showing attendance for date: " + selectedDate);
            Map<String, AttendanceRecord> map = new HashMap<>();
            
            if (recs != null) {
                for (AttendanceRecord r : recs) {
                    if (r.date.equals(selectedDate) && (selectedSection == null || r.section.equals(selectedSection))) {
                        map.put(r.rollNo, r);
                    }
                }
            }
            for (Student s : students) {
                if (selectedSection == null || s.section.equals(selectedSection)) {
                    AttendanceRecord r = map.get(s.rollNo);
                    if (r != null) {
                        model.addRow(new Object[]{false, r.date, r.rollNo, r.studentName, r.section, 
                                                 r.present ? "Present" : "Absent"});
                    } else {
                        model.addRow(new Object[]{false, selectedDate, s.rollNo, s.name, s.section, "Not Marked"});
                    }
                }
            }
        }
        
        System.out.println("Loaded " + model.getRowCount() + " rows successfully!");
    }

    // LOAD STUDENT ATTENDANCE
    private void loadStudentAttendance() {
        model.setRowCount(0);
        int total = 0, present = 0;
        List<AttendanceRecord> all = new ArrayList<>();
        for (String sub : subjects) {
            List<AttendanceRecord> recs = attendanceData.get(sub);
            if (recs != null) for (AttendanceRecord r : recs)
                if (r.studentName.equalsIgnoreCase(currentUser)) {
                    all.add(r);
                    total++;
                    if (r.present) present++;
                }
        }
        all.sort((a, b) -> b.date.compareTo(a.date));
        for (AttendanceRecord r : all) {
            String sub = "Unknown";
            for (Map.Entry<String, List<AttendanceRecord>> e : attendanceData.entrySet())
                if (e.getValue().contains(r)) { sub = e.getKey(); break; }
            model.addRow(new Object[]{r.date, r.rollNo, sub, r.present ? "Present" : "Absent"});
        }
        if (percentageLabel != null) {
            double pct = total > 0 ? present * 100.0 / total : 0;
            percentageLabel.setText(String.format("%.1f%%", pct));
            percentageLabel.setForeground(pct >= attendanceCriteria ? SUCCESS : DANGER);
        }
    }

    // STUDENT REPORT
    private void showStudentReport() {
        StringBuilder r = new StringBuilder("ATTENDANCE REPORT\n");
        r.append("Student: ").append(currentUser).append("\n");
        r.append("Criteria: ").append(String.format("%.1f%%", attendanceCriteria)).append("\n\n");
        int total = 0, present = 0;
        for (String sub : subjects) {
            List<AttendanceRecord> recs = attendanceData.get(sub);
            if (recs == null) continue;
            int st = 0, sp = 0;
            for (AttendanceRecord rec : recs)
                if (rec.studentName.equalsIgnoreCase(currentUser)) { st++; if (rec.present) sp++; }
            if (st > 0) {
                total += st;
                present += sp;
                double pct = sp * 100.0 / st;
                r.append(sub).append(": ").append(String.format("%.1f%%", pct));
                r.append(pct >= attendanceCriteria ? " ✅\n" : " ⚠️\n");
            }
        }
        r.append("\nOverall: ").append(String.format("%.1f%%", total > 0 ? present * 100.0 / total : 0));
        JTextArea ta = new JTextArea(r.toString());
        ta.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(ta), "📊 Report", JOptionPane.INFORMATION_MESSAGE);
    }

    // CHECK NOTIFICATIONS
    private void checkNotifications() {
        StringBuilder n = new StringBuilder("ALERTS\n");
        int total = 0, present = 0;
        for (String sub : subjects) {
            List<AttendanceRecord> recs = attendanceData.get(sub);
            if (recs != null) for (AttendanceRecord r : recs)
                if (r.studentName.equalsIgnoreCase(currentUser)) { total++; if (r.present) present++; }
        }
        double overall = total > 0 ? present * 100.0 / total : 100;
        boolean low = false;
        if (overall < attendanceCriteria && total > 0) {
            low = true;
            n.append("Overall: ").append(String.format("%.1f%%", overall)).append(" LOW!\n");
        }
        for (String sub : subjects) {
            List<AttendanceRecord> recs = attendanceData.get(sub);
            if (recs == null) continue;
            int st = 0, sp = 0;
            for (AttendanceRecord r : recs)
                if (r.studentName.equalsIgnoreCase(currentUser)) { st++; if (r.present) sp++; }
            if (st > 0) {
                double pct = sp * 100.0 / st;
                if (pct < attendanceCriteria) {
                    low = true;
                    n.append(sub).append(": ").append(String.format("%.1f%%", pct)).append(" LOW!\n");
                }
            }
        }
        if (!low) n.append("All good! ✅");
        JTextArea ta = new JTextArea(n.toString());
        ta.setEditable(false);
        JOptionPane.showMessageDialog(this, ta, "🔔 Alerts", low ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
    }

    // STUDENT AI TOOL
    private void showStudentAITool() {
        JDialog d = new JDialog(this, "🧮 Attendance Calculator", true);
        d.setSize(950, 750);
        d.setLocationRelativeTo(this);
        JPanel main = new JPanel(new BorderLayout(15, 15));
        main.setBorder(BorderFactory.createEmptyBorder(25, 25, 25, 25));
        main.setBackground(Color.WHITE);
        JPanel hdrPanel = new JPanel(new BorderLayout());
        hdrPanel.setBackground(new Color(243, 244, 246));
        hdrPanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(139, 92, 246), 3),
            BorderFactory.createEmptyBorder(20, 20, 20, 20)
        ));
        JLabel hdr = new JLabel("🧮 Attendance Assistant");
        hdr.setFont(new Font("Segoe UI", Font.BOLD, 24));
        hdr.setForeground(new Color(139, 92, 246));
        hdrPanel.add(hdr, BorderLayout.WEST);
        JLabel subHdr = new JLabel("Calculate how many classes you need!");
        subHdr.setFont(new Font("Segoe UI", Font.ITALIC, 14));
        subHdr.setForeground(new Color(107, 114, 128));
        hdrPanel.add(subHdr, BorderLayout.SOUTH);
        JPanel input = new JPanel(new GridBagLayout());
        input.setBackground(Color.WHITE);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(12, 15, 12, 15);
        gbc.gridx = 0; gbc.gridy = 0;
        JLabel targetLabel = new JLabel("🎯 Target %:");
        targetLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        input.add(targetLabel, gbc);
        gbc.gridx = 1;
        JSpinner targetSp = new JSpinner(new SpinnerNumberModel((int)attendanceCriteria, 0, 100, 1));
        targetSp.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        ((JSpinner.DefaultEditor) targetSp.getEditor()).getTextField().setPreferredSize(new Dimension(300, 42));
        input.add(targetSp, gbc);
        gbc.gridx = 0; gbc.gridy = 1;
        JLabel futureLabel = new JLabel("📚 Future Classes:");
        futureLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        input.add(futureLabel, gbc);
        gbc.gridx = 1;
        JSpinner futureSp = new JSpinner(new SpinnerNumberModel(20, 1, 100, 1));
        futureSp.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        ((JSpinner.DefaultEditor) futureSp.getEditor()).getTextField().setPreferredSize(new Dimension(300, 42));
        input.add(futureSp, gbc);
        JTextArea res = new JTextArea();
        res.setFont(new Font("Consolas", Font.PLAIN, 15));
        res.setEditable(false);
        res.setBackground(new Color(249, 250, 251));
        res.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        res.setLineWrap(false);
        JScrollPane scroll = new JScrollPane(res);
        scroll.setPreferredSize(new Dimension(900, 450));
        scroll.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 12));
        btns.setBackground(Color.WHITE);
        JButton calc = new JButton("🧮 Calculate");
        calc.setFont(new Font("Segoe UI", Font.BOLD, 16));
        calc.setBackground(new Color(139, 92, 246));
        calc.setForeground(Color.WHITE);
        calc.setFocusPainted(false);
        calc.setBorderPainted(false);
        calc.setPreferredSize(new Dimension(220, 50));
        calc.setCursor(new Cursor(Cursor.HAND_CURSOR));
        calc.addActionListener(e -> {
            res.setText("⏳ Calculating...\n\nPlease wait...");
            javax.swing.Timer timer = new javax.swing.Timer(800, ev -> {
                res.setText(calculateStudentAI((Integer)targetSp.getValue(), (Integer)futureSp.getValue()));
                res.setCaretPosition(0);
            });
            timer.setRepeats(false);
            timer.start();
        });
        btns.add(calc);
        JButton close = new JButton("✖️ Close");
        close.setFont(new Font("Segoe UI", Font.BOLD, 16));
        close.setBackground(DANGER);
        close.setForeground(Color.WHITE);
        close.setFocusPainted(false);
        close.setBorderPainted(false);
        close.setPreferredSize(new Dimension(150, 50));
        close.setCursor(new Cursor(Cursor.HAND_CURSOR));
        close.addActionListener(e -> d.dispose());
        btns.add(close);
        main.add(hdrPanel, BorderLayout.NORTH);
        JPanel centerPanel = new JPanel(new BorderLayout(10, 10));
        centerPanel.setBackground(Color.WHITE);
        centerPanel.add(input, BorderLayout.NORTH);
        centerPanel.add(scroll, BorderLayout.CENTER);
        main.add(centerPanel, BorderLayout.CENTER);
        main.add(btns, BorderLayout.SOUTH);
        d.add(main);
        d.setVisible(true);
    }

    // CALCULATE AI
    private String calculateStudentAI(int targetPercent, int futureClasses) {
        StringBuilder r = new StringBuilder();
        int total = 0, present = 0;
        for (String sub : subjects) {
            List<AttendanceRecord> recs = attendanceData.get(sub);
            if (recs != null) {
                for (AttendanceRecord ar : recs) {
                    if (ar.studentName.equalsIgnoreCase(currentUser)) {
                        total++;
                        if (ar.present) present++;
                    }
                }
            }
        }
        double current = total > 0 ? present * 100.0 / total : 0;
        r.append("╔════════════════════════════════════════════╗\n");
        r.append("║    ATTENDANCE CALCULATOR                   ║\n");
        r.append("╚════════════════════════════════════════════╝\n\n");
        r.append("📊 CURRENT STATUS\n");
        r.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        r.append("  Total: ").append(total).append("\n");
        r.append("  Present: ").append(present).append(" | Absent: ").append(total - present).append("\n");
        r.append("  Current %: ").append(String.format("%.2f%%", current)).append("\n\n");
        r.append("🎯 YOUR GOAL: ").append(targetPercent).append("%\n");
        r.append("📚 Future Classes: ").append(futureClasses).append("\n\n");
        int minRequired = 0;
        boolean canReach = false;
        for (int attend = 0; attend <= futureClasses; attend++) {
            double newPercent = (present + attend) * 100.0 / (total + futureClasses);
            if (newPercent >= targetPercent) {
                minRequired = attend;
                canReach = true;
                break;
            }
        }
        r.append("✨ RESULT\n");
        r.append("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n");
        if (!canReach) {
            r.append("🚨 CANNOT REACH TARGET!\n\n");
            double maxPossible = (present + futureClasses) * 100.0 / (total + futureClasses);
            r.append("   Max Possible: ").append(String.format("%.2f%%", maxPossible)).append("\n");
        } else {
            r.append("✅ TARGET ACHIEVABLE!\n\n");
            r.append("  • MUST Attend: ").append(minRequired).append(" out of ").append(futureClasses).append("\n");
            r.append("  • Can Miss: ").append(futureClasses - minRequired).append(" maximum\n");
        }
        return r.toString();
    }

    // STATUS RENDERER
    class StatusRenderer extends DefaultTableCellRenderer {
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c) {
            JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
            l.setFont(new Font("Segoe UI", Font.BOLD, 13));
            l.setHorizontalAlignment(CENTER);
            if ("Present".equals(v)) {
                l.setBackground(new Color(220, 252, 231));
                l.setForeground(SUCCESS);
                l.setText("✅ Present");
            } else if ("Absent".equals(v)) {
                l.setBackground(new Color(254, 226, 226));
                l.setForeground(DANGER);
                l.setText("❌ Absent");
            } else {
                l.setBackground(new Color(243, 244, 246));
                l.setForeground(new Color(107, 114, 128));
                l.setText("⚪ Not Marked");
            }
            l.setOpaque(true);
            return l;
        }
    }

    // SAVE DATA
    private void saveData() {
        try (ObjectOutputStream o = new ObjectOutputStream(new FileOutputStream(DATA_FILE))) {
            o.writeObject(subjects);
            o.writeObject(attendanceData);
            o.writeObject(studentCredentials);
            o.writeObject(students);
            o.writeObject(attendanceCriteria);
            o.writeObject(messages);
            o.writeObject(lectureSchedules);
            o.writeObject(sections);
            o.writeObject(teacherCredentials);
        } catch (Exception ignored) {}
    }

    // LOAD DATA
    @SuppressWarnings("unchecked")
    private static void loadData() {
        File f = new File(DATA_FILE);
        if (!f.exists()) {
            subjectsGlobal = new ArrayList<>();
            attendanceDataGlobal = new HashMap<>();
            studentsGlobal = new ArrayList<>();
            attendanceCriteriaGlobal = 75.0;
            messagesGlobal = new HashMap<>();
            lectureSchedulesGlobal = new HashMap<>();
            sectionsGlobal = new ArrayList<>();
            return;
        }
        try (ObjectInputStream o = new ObjectInputStream(new FileInputStream(DATA_FILE))) {
            subjectsGlobal = (List<String>) o.readObject();
            attendanceDataGlobal = (Map<String, List<AttendanceRecord>>) o.readObject();
            studentCredentials = (Map<String, String>) o.readObject();
            studentsGlobal = (List<Student>) o.readObject();
            attendanceCriteriaGlobal = (Double) o.readObject();
            try { messagesGlobal = (Map<String, List<Message>>) o.readObject(); }
            catch (Exception e) { messagesGlobal = new HashMap<>(); }
            try { lectureSchedulesGlobal = (Map<String, List<LectureSchedule>>) o.readObject(); }
            catch (Exception e) { lectureSchedulesGlobal = new HashMap<>(); }
            try { sectionsGlobal = (List<String>) o.readObject(); }
            catch (Exception e) { sectionsGlobal = new ArrayList<>(); }
            try { teacherCredentials = (Map<String, String>) o.readObject(); }
            catch (Exception e) { teacherCredentials = new HashMap<>(); teacherCredentials.put("teacher_ram", "pass123"); }
        } catch (Exception e) {
            subjectsGlobal = new ArrayList<>();
            attendanceDataGlobal = new HashMap<>();
            studentsGlobal = new ArrayList<>();
            attendanceCriteriaGlobal = 75.0;
            messagesGlobal = new HashMap<>();
            lectureSchedulesGlobal = new HashMap<>();
            sectionsGlobal = new ArrayList<>();
        }
    }

    // LOGIN SCREEN
    private static void showLoginScreen() {
        JFrame f = new JFrame("NIET - Smart Attendance");
        f.setSize(700, 700);
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLocationRelativeTo(null);

        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Color.WHITE);
        
        JPanel hdr = new JPanel(new BorderLayout());
        hdr.setBackground(Color.WHITE);

        JPanel center = new JPanel();
        center.setOpaque(true);
        center.setBackground(Color.WHITE);
        
        JPanel logo = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                try {
                    Image img = new ImageIcon("C:/Users/dkmau/Downloads/niet logo.jpg").getImage();
                    g2.drawImage(img, 0, 0, getWidth(), getHeight(), this);
                } catch (Exception e) {
                    // If logo not found, show college name
                    g2.setColor(new Color(220, 38, 38));
                    g2.setFont(new Font("Segoe UI", Font.BOLD, 20));
                    g2.drawString("NIET", 100, 60);
                }
            }
        };
        logo.setPreferredSize(new Dimension(250, 120));
        logo.setOpaque(false);
        center.add(logo);

        JPanel title = new JPanel(new GridLayout(4, 1, 0, 3));
        title.setOpaque(false);
        hdr.add(center, BorderLayout.CENTER);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(35, 50, 35, 50));

        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(12, 12, 12, 12);
        g.gridx = 0;
        g.gridy = 0;

        form.add(new JLabel("👤 Login As:"), g);
        JComboBox<String> type = new JComboBox<>(new String[]{"Teacher", "Student","Admin"});
        g.gridx = 1;
        form.add(type, g);
        g.gridx = 0;
        g.gridy = 1;
        form.add(new JLabel("📧 Username:"), g);
        JTextField user = new JTextField(20);
        g.gridx = 1;
        form.add(user, g);
        g.gridx = 0;
        g.gridy = 2;
        form.add(new JLabel("🔒 Password:"), g);
        JPasswordField pass = new JPasswordField(20);
        g.gridx = 1;
        form.add(pass, g);
        JButton login = new JButton("🚀 Login");

        login.setFont(new Font("Segoe UI", Font.BOLD, 15));
        login.setBackground(new Color(16, 185, 129));
        login.setForeground(Color.WHITE);
        login.setFocusPainted(false);
        login.setBorderPainted(false);
        login.setPreferredSize(new Dimension(160, 44));
        g.gridy = 3;
        g.insets = new Insets(25, 12, 12, 12);
        form.add(login, g);

        login.addActionListener(e -> {
            String u = user.getText().trim();
            String p = new String(pass.getPassword());
            String t = type.getSelectedItem().toString().toLowerCase();
            if (u.isEmpty() || p.isEmpty()) {
                JOptionPane.showMessageDialog(f, "❌ Please enter username and password!");
                return;
            }
            
            System.out.println("Login attempt - User: " + u + ", Type: " + t);
            
            if (t.equals("teacher")) {
                // Teacher login fix
                teacherCredentials.putIfAbsent(u, p); // Add if new teacher
                
                if (teacherCredentials.containsKey(u) && teacherCredentials.get(u).equals(p)) {
                    System.out.println("Teacher login successful!");
                    f.dispose();
                    SwingUtilities.invokeLater(() -> {
                        try {
                            SmartAttendanceSystem system = new SmartAttendanceSystem(u, "teacher");
                            system.setVisible(true);
                            System.out.println("Teacher window opened!");
                        } catch (Exception ex) {
                            System.err.println("Error opening teacher window: " + ex.getMessage());
                            ex.printStackTrace();
                        }
                    });
                } else {
                    JOptionPane.showMessageDialog(f, "❌ Invalid teacher credentials!");
                }
            } 
            else if (t.equals("student")) {
                if (p.equals(u + "123")) {
                    studentCredentials.putIfAbsent(u, p);
                    f.dispose();
                    SwingUtilities.invokeLater(() -> {
                        SmartAttendanceSystem system = new SmartAttendanceSystem(u, "student");
                        system.setVisible(true);
                    });
                } else {
                    JOptionPane.showMessageDialog(f, "❌ Invalid credentials! Password should be: " + u + "123");
                }
            } 
            else if (t.equals("admin")) {
                if (u.equalsIgnoreCase("admin") && p.equals("admin123")) {
                    f.dispose();
                    SwingUtilities.invokeLater(() -> {
                        SmartAttendanceSystem system = new SmartAttendanceSystem(u, "admin");
                        system.setVisible(true);
                    });
                } else {
                    JOptionPane.showMessageDialog(f, "❌ Invalid admin credentials!");
                }
            }
        });
        
        pass.addActionListener(e -> login.doClick());
        
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER));
        foot.setBackground(new Color(249, 250, 251));
        foot.setPreferredSize(new Dimension(550, 45));
        JLabel copy = new JLabel("© 2025 NIET Greater Noida - Get Future Ready");
        copy.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        copy.setForeground(new Color(107, 114, 128));
        foot.add(copy);
        
        main.add(hdr, BorderLayout.NORTH);
        main.add(form, BorderLayout.CENTER);
        main.add(foot, BorderLayout.SOUTH);
        f.add(main);
        f.setVisible(true);
    }
    // ========== METHOD 1: MANAGE SUBJECTS AND SECTIONS ==========
private void manageSubjectsAndSections() {
    JDialog d = new JDialog(this, "⚙️ Manage System", true);
    d.setSize(900, 600);
    d.setLocationRelativeTo(this);
    
    JPanel main = new JPanel(new BorderLayout(15, 15));
    main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    main.setBackground(Color.WHITE);
    
    JTabbedPane tabs = new JTabbedPane();
    
    // SUBJECTS TAB
    JPanel subjectPanel = new JPanel(new BorderLayout(10, 10));
    subjectPanel.setBackground(Color.WHITE);
    
    DefaultListModel<String> subjectModel = new DefaultListModel<>();
    for (String sub : subjects) subjectModel.addElement(sub);
    JList<String> subjectList = new JList<>(subjectModel);
    subjectList.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    
    JPanel subjectBtnPanel = new JPanel(new FlowLayout());
    
    JButton addSubBtn = new JButton("➕ Add Subject");
    addSubBtn.setBackground(SUCCESS);
    addSubBtn.setForeground(Color.WHITE);
    addSubBtn.addActionListener(e -> {
        String sub = JOptionPane.showInputDialog(d, "Enter Subject Name:");
        if (sub != null && !sub.trim().isEmpty() && !subjects.contains(sub.trim())) {
            subjects.add(sub.trim());
            subjectModel.addElement(sub.trim());
            saveData();
            JOptionPane.showMessageDialog(d, "✅ Subject added!");
        }
    });
    
    JButton remSubBtn = new JButton("➖ Remove Subject");
    remSubBtn.setBackground(DANGER);
    remSubBtn.setForeground(Color.WHITE);
    remSubBtn.addActionListener(e -> {
        String selected = subjectList.getSelectedValue();
        if (selected != null) {
            int confirm = JOptionPane.showConfirmDialog(d, 
                "Remove subject '" + selected + "'?\nAll attendance data will be lost!",
                "Confirm", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                subjects.remove(selected);
                subjectModel.removeElement(selected);
                attendanceData.remove(selected);
                saveData();
                JOptionPane.showMessageDialog(d, "✅ Subject removed!");
            }
        }
    });
    
    subjectBtnPanel.add(addSubBtn);
    subjectBtnPanel.add(remSubBtn);
    
    subjectPanel.add(new JScrollPane(subjectList), BorderLayout.CENTER);
    subjectPanel.add(subjectBtnPanel, BorderLayout.SOUTH);
    
    // SECTIONS TAB
    JPanel sectionPanel = new JPanel(new BorderLayout(10, 10));
    sectionPanel.setBackground(Color.WHITE);
    
    DefaultListModel<String> sectionModel = new DefaultListModel<>();
    for (String sec : sections) sectionModel.addElement(sec);
    JList<String> sectionList = new JList<>(sectionModel);
    sectionList.setFont(new Font("Segoe UI", Font.PLAIN, 14));
    
    JPanel sectionBtnPanel = new JPanel(new FlowLayout());
    
    JButton addSecBtn = new JButton("➕ Add Section");
    addSecBtn.setBackground(SUCCESS);
    addSecBtn.setForeground(Color.WHITE);
    addSecBtn.addActionListener(e -> {
        String sec = JOptionPane.showInputDialog(d, "Enter Section Name:");
        if (sec != null && !sec.trim().isEmpty() && !sections.contains(sec.trim())) {
            sections.add(sec.trim());
            sectionModel.addElement(sec.trim());
            saveData();
            JOptionPane.showMessageDialog(d, "✅ Section added!");
        }
    });
    
    JButton remSecBtn = new JButton("➖ Remove Section");
    remSecBtn.setBackground(DANGER);
    remSecBtn.setForeground(Color.WHITE);
    remSecBtn.addActionListener(e -> {
        String selected = sectionList.getSelectedValue();
        if (selected != null) {
            int confirm = JOptionPane.showConfirmDialog(d, 
                "Remove section '" + selected + "'?",
                "Confirm", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                sections.remove(selected);
                sectionModel.removeElement(selected);
                saveData();
                JOptionPane.showMessageDialog(d, "✅ Section removed!");
            }
        }
    });
    
    sectionBtnPanel.add(addSecBtn);
    sectionBtnPanel.add(remSecBtn);
    
    sectionPanel.add(new JScrollPane(sectionList), BorderLayout.CENTER);
    sectionPanel.add(sectionBtnPanel, BorderLayout.SOUTH);
    
    tabs.addTab("📚 Subjects", subjectPanel);
    tabs.addTab("📑 Sections", sectionPanel);
    
    main.add(tabs, BorderLayout.CENTER);
    
    JButton closeBtn = new JButton("✖️ Close");
    closeBtn.setBackground(DANGER);
    closeBtn.setForeground(Color.WHITE);
    closeBtn.addActionListener(e -> d.dispose());
    
    JPanel btnPanel = new JPanel(new FlowLayout());
    btnPanel.add(closeBtn);
    main.add(btnPanel, BorderLayout.SOUTH);
    
    d.add(main);
    d.setVisible(true);
}

// ========== METHOD 2: SHOW SETTINGS (SIMPLE VERSION) ==========
private void showSettings() {
    manageSubjectsAndSections(); 
}
     // SEND MESSAGE - WORKS FOR BOTH TEACHER AND STUDENT
private void sendMessage() {
    if (userType.equals("teacher")) {
        // ===== TEACHER SENDING MESSAGE TO STUDENTS =====
        if (students.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "❌ No students available!",
                "Error",
                JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        // Create student list
        JComboBox<Student> studentCombo = new JComboBox<>();
        for (Student s : students) {
            studentCombo.addItem(s);
        }
        studentCombo.setPreferredSize(new Dimension(300, 30));
        
        JComboBox<String> subjectCombo = new JComboBox<>(subjects.toArray(new String[0]));
        subjectCombo.setPreferredSize(new Dimension(300, 30));
        
        JTextField topicField = new JTextField(20);
        topicField.setPreferredSize(new Dimension(300, 30));
        
        JTextArea messageArea = new JTextArea(5, 20);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        JScrollPane messageScroll = new JScrollPane(messageArea);
        messageScroll.setPreferredSize(new Dimension(300, 100));
        
        // Create panel
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(8, 8, 8, 8);
        
        // To (Student)
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel toLabel = new JLabel("👤 To Student: ");
        toLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(toLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(studentCombo, gbc);
        
        // Subject
        gbc.gridx = 0; gbc.gridy = 1;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel subLabel = new JLabel("📚 Subject: ");
        subLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(subLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(subjectCombo, gbc);
        
        // Topic
        gbc.gridx = 0; gbc.gridy = 2;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel topicLabel = new JLabel("📝 Topic: ");
        topicLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(topicLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(topicField, gbc);
        
        // Message
        gbc.gridx = 0; gbc.gridy = 3;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.NORTHEAST;
        JLabel msgLabel = new JLabel("💬 Message: ");
        msgLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(msgLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(messageScroll, gbc);
        
        // Show dialog
        int result = JOptionPane.showConfirmDialog(
            this,
            panel,
            "📨 Send Message to Student",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE
        );
        
        if (result == JOptionPane.OK_OPTION) {
            Student student = (Student) studentCombo.getSelectedItem();
            String subject = (String) subjectCombo.getSelectedItem();
            String topic = topicField.getText().trim();
            String message = messageArea.getText().trim();
            if (topic.isEmpty()) {
                JOptionPane.showMessageDialog(this, 
                    "⚠ Please enter a topic!",
                    "Validation Error",
                    JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (message.isEmpty()) {
                JOptionPane.showMessageDialog(this, 
                    "⚠ Please enter a message!",
                    "Validation Error",
                    JOptionPane.WARNING_MESSAGE);
                return;
            }
            
            // Create and send message
            String fullSubject = subject + " - " + topic;
            Message msg = new Message(currentUser, student.rollNo, fullSubject, message);
            messages.computeIfAbsent(student.rollNo.toLowerCase(), k -> new ArrayList<>()).add(msg);
            
            saveData();
            
            JOptionPane.showMessageDialog(this, 
                "✅ Message Sent Successfully!\n\n" +
                "To: " + student.name + " (" + student.rollNo + ")\n" +
                "Subject: " + subject + "\n" +
                "Topic: " + topic,
                "Success",
                JOptionPane.INFORMATION_MESSAGE);
        }
        
    } else if (userType.equals("student")) {
        // STUDENT SENDING MESSAGE TO TEACHER
        Set<String> teachers = new HashSet<>();
        for (String k : teacherCredentials.keySet()) {
            teachers.add(k);
        }
        
        if (teachers.isEmpty()) {
            JOptionPane.showMessageDialog(this, 
                "❌ No teachers available!\n\nPlease contact admin.",
                "Error",
                JOptionPane.ERROR_MESSAGE);
            return;
        }
        JComboBox<String> teacherCombo = new JComboBox<>();
        for (String teacher : teachers) {
            teacherCombo.addItem(teacher);
        }
        teacherCombo.setPreferredSize(new Dimension(300, 30));
        JComboBox<String> subjectCombo = new JComboBox<>(subjects.toArray(new String[0]));
        subjectCombo.setPreferredSize(new Dimension(300, 30));
        JTextField queryField = new JTextField(20);
        queryField.setPreferredSize(new Dimension(300, 30));
        JTextArea messageArea = new JTextArea(5, 20);
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        JScrollPane messageScroll = new JScrollPane(messageArea);
        messageScroll.setPreferredSize(new Dimension(300, 100));
        
        // Create panel with proper layout
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(8, 8, 8, 8);
        
        // To (Teacher)
        gbc.gridx = 0; gbc.gridy = 0;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel toLabel = new JLabel("👨‍🏫 To Teacher: ");
        toLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(toLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(teacherCombo, gbc);
        
        // Subject
        gbc.gridx = 0; gbc.gridy = 1;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel subLabel = new JLabel("📚 Subject: ");
        subLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(subLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(subjectCombo, gbc);
        
        // Query/Topic
        gbc.gridx = 0; gbc.gridy = 2;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.EAST;
        JLabel queryLabel = new JLabel("❓ Query: ");
        queryLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(queryLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(queryField, gbc);
        
        // Message
        gbc.gridx = 0; gbc.gridy = 3;
        gbc.weightx = 0;
        gbc.anchor = GridBagConstraints.NORTHEAST;
        JLabel msgLabel = new JLabel("💬 Message: ");
        msgLabel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        panel.add(msgLabel, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(messageScroll, gbc);
        
        // Show dialog
        int result = JOptionPane.showConfirmDialog(
            this,
            panel,
            "📨 Send Message to Teacher",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE
        );
        
        if (result == JOptionPane.OK_OPTION) {
            String teacher = (String) teacherCombo.getSelectedItem();
            String subject = (String) subjectCombo.getSelectedItem();
            String query = queryField.getText().trim();
            String message = messageArea.getText().trim();
            
            // Validation
            if (query.isEmpty()) {
                JOptionPane.showMessageDialog(this, 
                    "⚠ Please enter your query!",
                    "Validation Error",
                    JOptionPane.WARNING_MESSAGE);
                return;
            }
            
            if (message.isEmpty()) {
                JOptionPane.showMessageDialog(this, 
                    "⚠ Please enter a message!",
                    "Validation Error",
                    JOptionPane.WARNING_MESSAGE);
                return;
            }
            
            // Create and send message
            String fullSubject = subject + " - " + query;
            Message msg = new Message(currentUser, teacher, fullSubject, message);
            messages.computeIfAbsent(teacher, k -> new ArrayList<>()).add(msg);
            
            saveData();
            
            JOptionPane.showMessageDialog(this, 
                "✅ Message Sent Successfully!\n\n" +
                "To: " + teacher + "\n" +
                "Subject: " + subject + "\n" +
                "Query: " + query,
                "Success",
                JOptionPane.INFORMATION_MESSAGE);
        }
    }
}

    // TEACHER INBOX METHOD - ADD THIS
private void showTeacherInbox() {
    JDialog d = new JDialog(this, "📥 My Inbox", true);
    d.setSize(900, 550);
    d.setLocationRelativeTo(this);
    
    JPanel main = new JPanel(new BorderLayout(15, 15));
    main.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    main.setBackground(Color.WHITE);
    
    // Title
    JLabel title = new JLabel("📥 My Messages", SwingConstants.CENTER);
    title.setFont(new Font("Segoe UI", Font.BOLD, 22));
    title.setForeground(new Color(139, 92, 246));
    main.add(title, BorderLayout.NORTH);
    
    // Table
    String[] cols = {"From", "Subject", "Message", "Time"};
    DefaultTableModel model = new DefaultTableModel(cols, 0) {
        @Override
        public boolean isCellEditable(int r, int c) { 
            return false; 
        }
    };
    
    // Get messages for current teacher
    List<Message> teacherMessages = messages.getOrDefault(currentUser, new ArrayList<>());
    if (teacherMessages.isEmpty()) {
        model.addRow(new Object[]{"", "No messages", "You have no new messages", ""});
    } else {
        teacherMessages.sort((a, b) -> b.timestamp.compareTo(a.timestamp));        
        for (Message msg : teacherMessages) {
            model.addRow(new Object[]{
                msg.from,
                msg.subject,
                msg.message,
                msg.timestamp
            });
        }
    }
    
    JTable table = new JTable(model);
    table.setRowHeight(40);
    table.setFont(new Font("Segoe UI", Font.PLAIN, 13));
    table.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 14));
    table.getTableHeader().setBackground(new Color(139, 92, 246));
    table.getTableHeader().setForeground(Color.WHITE);
    table.getColumnModel().getColumn(2).setPreferredWidth(300);
    JScrollPane scrollPane = new JScrollPane(table);
    main.add(scrollPane, BorderLayout.CENTER);
    JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 10));
    btnPanel.setBackground(Color.WHITE);
    
    // Refresh button
    JButton refreshBtn = new JButton("🔄 Refresh");
    refreshBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
    refreshBtn.setBackground(INFO);
    refreshBtn.setForeground(Color.WHITE);
    refreshBtn.setFocusPainted(false);
    refreshBtn.setPreferredSize(new Dimension(130, 40));
    refreshBtn.addActionListener(e -> {
        d.dispose();
        showTeacherInbox();  
    });
    
    // Delete button
    JButton deleteBtn = new JButton("🗑️ Delete Selected");
    deleteBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
    deleteBtn.setBackground(DANGER);
    deleteBtn.setForeground(Color.WHITE);
    deleteBtn.setFocusPainted(false);
    deleteBtn.setPreferredSize(new Dimension(180, 40));
    deleteBtn.addActionListener(e -> {
        int selectedRow = table.getSelectedRow();
        if (selectedRow >= 0 && !teacherMessages.isEmpty()) {
            int confirm = JOptionPane.showConfirmDialog(d, 
                "Delete this message?", 
                "Confirm Delete", 
                JOptionPane.YES_NO_OPTION);
            
            if (confirm == JOptionPane.YES_OPTION) {
                teacherMessages.remove(selectedRow);
                messages.put(currentUser, teacherMessages);
                saveData();
                
                model.removeRow(selectedRow);
                JOptionPane.showMessageDialog(d, "✅ Message deleted!");
                
                if (model.getRowCount() == 0) {
                    model.addRow(new Object[]{"", "No messages", "You have no new messages", ""});
                }
            }
        } else {
            JOptionPane.showMessageDialog(d, "⚠️ Please select a message to delete!");
        }
    });
    
    // Close button
    JButton closeBtn = new JButton("✖️ Close");
    closeBtn.setFont(new Font("Segoe UI", Font.BOLD, 14));
    closeBtn.setBackground(new Color(100, 116, 139));
    closeBtn.setForeground(Color.WHITE);
    closeBtn.setFocusPainted(false);
    closeBtn.setPreferredSize(new Dimension(120, 40));
    closeBtn.addActionListener(e -> d.dispose());
    
    btnPanel.add(refreshBtn);
    btnPanel.add(deleteBtn);
    btnPanel.add(closeBtn);
    
    main.add(btnPanel, BorderLayout.SOUTH);
    
    d.add(main);
    d.setVisible(true);
}

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception ignored) {}
        loadData();
        SwingUtilities.invokeLater(() -> showLoginScreen());
    }
}