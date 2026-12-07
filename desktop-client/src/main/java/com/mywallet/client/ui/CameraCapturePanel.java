package com.mywallet.client.ui;

import com.github.sarxos.webcam.Webcam;
import com.mywallet.client.net.DesktopLocationHelper;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Giao diện Camera (activity_camera.xml) & Nhập giao dịch sau chụp (activity_post_capture.xml)
 * chuẩn UI Pro Max + sao chép màu, gradient, dropdown inline và nhập thập phân từ APK gốc.
 */
public class CameraCapturePanel extends JPanel {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final CardLayout steps = new CardLayout();
    private final Runnable onCancel;
    private final BiConsumer<Map<String, Object>, Boolean> onSaveTx;
    private final Consumer<List<Map<String, Object>>> onSaveBatch;

    private List<Map<String, Object>> categories = new ArrayList<>();
    private List<Map<String, Object>> wallets = new ArrayList<>();

    // Camera state
    private int flashMode = 0; // 0=Tắt, 1=Bật, 2=Tự động
    private boolean frontCamera = false;
    private int zoomIndex = 1; // 0=.5x, 1=1x, 2=2x
    private int activeCameraIndex = 0;
    private volatile Webcam activeWebcam;
    private volatile boolean cameraRunning = false;
    private volatile BufferedImage liveFrame = null;
    private String cameraStatusText = "Đang bật camera thật...";
    private final ExecutorService cameraExec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mywallet-webcam");
        t.setDaemon(true);
        return t;
    });
    private BufferedImage viewfinderSample;
    private JLabel lblFlashIcon, lblFlashText;
    private JLabel btnZoom05, btnZoom1x, btnZoom2x;
    private ViewfinderCanvas viewfinder;

    // Post-capture state
    private BufferedImage capturedPhoto = null;
    private boolean isNoPhoto = true;
    private boolean isExpense = true;
    private String selectedCat = "Ăn uống";
    private String selectedWallet = "Wallet";
    private LocalDate selectedDate = LocalDate.now(VN_ZONE);

    // Inline Dropdown state (activity_post_capture.xml lines 316-444)
    private int openDropdown = 0; // 0=None, 1=Category, 2=Wallet
    private JPanel dropdownContainer;
    private JPanel dropdownListPanel;
    private JPanel toggleAndDateWrap;

    private PostCaptureCard postCard;
    private JLabel lblAmountSign;
    private JTextField txtAmount;
    private JTextField txtNote;
    private GlassGradientBox glassAmountBox;
    private TranslucentPillButton btnCatPill, btnWalletPill;
    private Theme.RoundButton btnDatePill;
    private Theme.RoundButton btnTypeExp, btnTypeInc;
    private JPanel shareCol;

    // Batch Input full-screen state (activity_batch_input.xml)
    private String batchWallet = "Wallet";
    private JTextArea batchTextArea;
    private Theme.RoundButton btnBatchDatePill, btnBatchWalletPill;
    private JPanel batchPreviewList;
    private JLabel lblBatchCountBadge, lblBatchExpTotal, lblBatchIncTotal;
    private BatchGradientSaveBtn btnBatchSave;
    private final List<Map<String, Object>> batchParsedItems = new ArrayList<>();

    public CameraCapturePanel(Runnable onCancel,
                              BiConsumer<Map<String, Object>, Boolean> onSaveTx,
                              Consumer<List<Map<String, Object>>> onSaveBatch) {
        this.onCancel = onCancel;
        this.onSaveTx = onSaveTx;
        this.onSaveBatch = onSaveBatch;
        setLayout(steps);
        setBackground(Color.BLACK);
        setOpaque(true);

        try {
            var url = getClass().getResource("/img_trans_mouse.png");
            if (url != null) viewfinderSample = ImageIO.read(url);
        } catch (Exception ignored) {}

        add(buildCameraView(), "CAMERA");
        add(buildPostCaptureView(), "POST_CAPTURE");
        add(buildBatchInputView(), "BATCH_INPUT");
    }

    public void openCamera(List<Map<String, Object>> categories,
                           List<Map<String, Object>> wallets,
                           LocalDate defaultDate) {
        this.categories = categories != null ? categories : List.of();
        this.wallets = wallets != null ? wallets : List.of();
        this.selectedDate = defaultDate != null ? defaultDate : LocalDate.now(VN_ZONE);
        this.capturedPhoto = null;
        this.isNoPhoto = true;
        this.isExpense = true;
        this.openDropdown = 0;
        this.selectedCat = defaultCategoryForMode(true);
        this.selectedWallet = !this.wallets.isEmpty() ? Theme.str(this.wallets.get(0).get("name")) : "Wallet";
        syncPostCaptureUI();
        steps.show(this, "CAMERA");
        startLiveCamera();
        DesktopLocationHelper.refreshAsync(null);
    }

    private void startLiveCamera() {
        cameraRunning = true;
        liveFrame = null;
        cameraStatusText = "Đang khởi động camera...";
        viewfinder.repaint();
        cameraExec.submit(() -> {
            try {
                List<Webcam> cams = Webcam.getWebcams();
                if (cams == null || cams.isEmpty()) {
                    cameraStatusText = "Không tìm thấy webcam trên máy";
                    SwingUtilities.invokeLater(viewfinder::repaint);
                    return;
                }
                if (activeCameraIndex >= cams.size()) activeCameraIndex = 0;
                Webcam cam = cams.get(activeCameraIndex);
                Dimension[] sizes = cam.getViewSizes();
                if (sizes != null && sizes.length > 0) {
                    cam.setViewSize(sizes[sizes.length - 1]);
                }
                if (!cameraRunning) return;
                if (!cam.isOpen()) cam.open(true);
                activeWebcam = cam;
                while (cameraRunning && cam.isOpen()) {
                    BufferedImage frame = cam.getImage();
                    if (frame != null) {
                        liveFrame = frame;
                        SwingUtilities.invokeLater(viewfinder::repaint);
                    }
                    Thread.sleep(33);
                }
            } catch (Exception ex) {
                cameraStatusText = "Không mở được camera: " + ex.getMessage();
                SwingUtilities.invokeLater(viewfinder::repaint);
            }
        });
    }

    public void stopLiveCamera() {
        cameraRunning = false;
        Webcam cam = activeWebcam;
        activeWebcam = null;
        if (cam != null) {
            cameraExec.submit(() -> {
                try { if (cam.isOpen()) cam.close(); } catch (Exception ignored) {}
            });
        }
    }

    private String defaultCategoryForMode(boolean exp) {
        String want = exp ? "EXPENSE" : "INCOME";
        for (Map<String, Object> c : categories) {
            if (want.equalsIgnoreCase(Theme.str(c.get("type")))) {
                return Theme.str(c.get("name"));
            }
        }
        return exp ? "Ăn uống" : "Lương";
    }

    // ==================== STEP 1: CAMERA VIEW (activity_camera.xml) ====================

    private JPanel buildCameraView() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Color.BLACK);
        root.setBorder(new EmptyBorder(16, 18, 20, 18));

        // Top Bar: "Hủy" pill (#26272B, radius 20dp)
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);
        topBar.setBorder(new EmptyBorder(2, 0, 12, 0));
        Theme.RoundButton btnCancel = new Theme.RoundButton("Hủy", 36, Color.decode("#26272B"), Color.WHITE, null);
        btnCancel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnCancel.setBorder(new EmptyBorder(8, 22, 8, 22));
        btnCancel.addActionListener(e -> { stopLiveCamera(); onCancel.run(); });
        topBar.add(btnCancel, BorderLayout.WEST);
        root.add(topBar, BorderLayout.NORTH);

        // Center 1:1 Rounded Square Viewfinder (40dp radius)
        viewfinder = new ViewfinderCanvas();
        viewfinder.setPreferredSize(new Dimension(380, 380));
        viewfinder.setMaximumSize(new Dimension(396, 396));
        viewfinder.setLayout(new BorderLayout());

        // Top Inside Viewfinder Controls: Flash (#50000000 circle) & Flip Camera (#50000000 circle)
        JPanel topControls = new JPanel(new BorderLayout());
        topControls.setOpaque(false);
        topControls.setBorder(new EmptyBorder(16, 16, 0, 16));

        JPanel flashWrap = new JPanel();
        flashWrap.setOpaque(false);
        flashWrap.setLayout(new BoxLayout(flashWrap, BoxLayout.Y_AXIS));
        flashWrap.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Theme.RoundPanel flashCircle = new Theme.RoundPanel(new BorderLayout(), 44, new Color(0, 0, 0, 110), null);
        flashCircle.setPreferredSize(new Dimension(42, 42));
        flashCircle.setMaximumSize(new Dimension(42, 42));
        flashCircle.setAlignmentX(Component.CENTER_ALIGNMENT);
        lblFlashIcon = new JLabel(Theme.vectorIcon(Theme.IconKind.FLASH_OFF, Color.WHITE, 19), SwingConstants.CENTER);
        flashCircle.add(lblFlashIcon, BorderLayout.CENTER);

        lblFlashText = new JLabel("Tắt", SwingConstants.CENTER);
        lblFlashText.setAlignmentX(Component.CENTER_ALIGNMENT);
        lblFlashText.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblFlashText.setForeground(Color.WHITE);
        flashWrap.add(flashCircle);
        flashWrap.add(Box.createVerticalStrut(4));
        flashWrap.add(lblFlashText);
        flashWrap.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { cycleFlash(); }
        });

        Theme.RoundPanel flipCircle = new Theme.RoundPanel(new BorderLayout(), 44, new Color(0, 0, 0, 110), null);
        flipCircle.setPreferredSize(new Dimension(42, 42));
        flipCircle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        flipCircle.add(new JLabel(Theme.vectorIcon(Theme.IconKind.CAMERA_FLIP, Color.WHITE, 19), SwingConstants.CENTER), BorderLayout.CENTER);
        flipCircle.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                stopLiveCamera();
                frontCamera = !frontCamera;
                activeCameraIndex++;
                startLiveCamera();
            }
        });

        JPanel flipWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        flipWrap.setOpaque(false);
        flipWrap.add(flipCircle);

        topControls.add(flashWrap, BorderLayout.WEST);
        topControls.add(flipWrap, BorderLayout.EAST);
        viewfinder.add(topControls, BorderLayout.NORTH);

        // Floating Zoom Pill (#70000000, radius 20dp)
        JPanel zoomRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 14));
        zoomRow.setOpaque(false);
        Theme.RoundPanel zoomPill = new Theme.RoundPanel(new FlowLayout(FlowLayout.CENTER, 12, 6), 34, new Color(0, 0, 0, 145), null);
        btnZoom05 = zoomLabel(".5x", 0);
        btnZoom1x = zoomLabel("1x", 1);
        btnZoom2x = zoomLabel("2x", 2);
        zoomPill.add(btnZoom05);
        zoomPill.add(btnZoom1x);
        zoomPill.add(btnZoom2x);
        zoomRow.add(zoomPill);
        viewfinder.add(zoomRow, BorderLayout.SOUTH);

        JPanel centerHolder = new JPanel(new GridBagLayout());
        centerHolder.setOpaque(false);
        centerHolder.add(viewfinder);
        root.add(centerHolder, BorderLayout.CENTER);

        // Bottom Controls Panel (exact activity_camera.xml)
        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setBorder(new EmptyBorder(14, 0, 4, 0));

        JPanel shutterRow = new JPanel(new BorderLayout());
        shutterRow.setOpaque(false);
        shutterRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));

        JPanel spacerL = new JPanel(); spacerL.setOpaque(false); spacerL.setPreferredSize(new Dimension(56, 56));

        GradientShutterButton btnShutter = new GradientShutterButton();
        btnShutter.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { captureFromViewfinder(); }
        });
        JPanel shutterCenter = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 2));
        shutterCenter.setOpaque(false);
        shutterCenter.add(btnShutter);

        Theme.RoundPanel btnMenu = new Theme.RoundPanel(new BorderLayout(), 46, new Color(39, 39, 42, 230), null);
        btnMenu.setPreferredSize(new Dimension(44, 44));
        btnMenu.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnMenu.setToolTipText("Nhập hàng loạt (Batch Input)");
        btnMenu.add(new JLabel(Theme.vectorIcon(Theme.IconKind.MENU_LINES, Color.WHITE, 20), SwingConstants.CENTER), BorderLayout.CENTER);
        btnMenu.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { openBatchInputDialog(); }
        });
        JPanel menuHolder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 18));
        menuHolder.setOpaque(false);
        menuHolder.add(btnMenu);

        shutterRow.add(spacerL, BorderLayout.WEST);
        shutterRow.add(shutterCenter, BorderLayout.CENTER);
        shutterRow.add(menuHolder, BorderLayout.EAST);

        // "Chọn từ thư viện" Pill (#261234 solid, radius 24dp, #C084FC bold)
        Theme.RoundButton btnGallery = new Theme.RoundButton("Chọn từ thư viện", 44, Color.decode("#261234"), Color.decode("#C084FC"), null);
        btnGallery.setIcon(Theme.vectorIcon(Theme.IconKind.GALLERY, Color.decode("#C084FC"), 19));
        btnGallery.setIconTextGap(10);
        btnGallery.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnGallery.setBorder(new EmptyBorder(11, 24, 11, 24));
        btnGallery.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnGallery.addActionListener(e -> pickFromGallery());

        JLabel btnSkip = new JLabel("Bỏ qua ảnh", SwingConstants.CENTER);
        btnSkip.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnSkip.setForeground(Color.decode("#94A3B8"));
        btnSkip.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnSkip.setBorder(new EmptyBorder(12, 16, 4, 16));
        btnSkip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnSkip.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                stopLiveCamera();
                capturedPhoto = null;
                isNoPhoto = true;
                openPostCapture(true);
            }
        });

        bottom.add(shutterRow);
        bottom.add(Box.createVerticalStrut(14));
        bottom.add(btnGallery);
        bottom.add(btnSkip);
        root.add(bottom, BorderLayout.SOUTH);

        updateZoomLabels();
        return root;
    }

    private void cycleFlash() {
        flashMode = (flashMode + 1) % 3;
        if (flashMode == 0) {
            lblFlashIcon.setIcon(Theme.vectorIcon(Theme.IconKind.FLASH_OFF, Color.WHITE, 19));
            lblFlashText.setText("Tắt");
            lblFlashText.setForeground(Color.WHITE);
        } else if (flashMode == 1) {
            lblFlashIcon.setIcon(Theme.vectorIcon(Theme.IconKind.FLASH_ON, Color.decode("#FACC15"), 19));
            lblFlashText.setText("Bật");
            lblFlashText.setForeground(Color.decode("#FACC15"));
        } else {
            lblFlashIcon.setIcon(Theme.vectorIcon(Theme.IconKind.FLASH_ON, Color.WHITE, 19));
            lblFlashText.setText("Tự động");
            lblFlashText.setForeground(Color.WHITE);
        }
        viewfinder.repaint();
    }

    private JLabel zoomLabel(String text, int idx) {
        JLabel l = new JLabel(text);
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.setBorder(new EmptyBorder(0, 4, 0, 4));
        l.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                zoomIndex = idx;
                updateZoomLabels();
                viewfinder.repaint();
            }
        });
        return l;
    }

    private void updateZoomLabels() {
        btnZoom05.setForeground(zoomIndex == 0 ? Color.decode("#FACC15") : Color.WHITE);
        btnZoom05.setFont(new Font("Segoe UI", Font.BOLD, zoomIndex == 0 ? 13 : 12));
        btnZoom1x.setForeground(zoomIndex == 1 ? Color.decode("#FACC15") : Color.WHITE);
        btnZoom1x.setFont(new Font("Segoe UI", Font.BOLD, zoomIndex == 1 ? 13 : 12));
        btnZoom2x.setForeground(zoomIndex == 2 ? Color.decode("#FACC15") : Color.WHITE);
        btnZoom2x.setFont(new Font("Segoe UI", Font.BOLD, zoomIndex == 2 ? 13 : 12));
    }

    private void captureFromViewfinder() {
        BufferedImage frame = liveFrame != null ? liveFrame : viewfinderSample;
        stopLiveCamera();
        if (frame != null) {
            int sq = Math.min(frame.getWidth(), frame.getHeight());
            int x = (frame.getWidth() - sq) / 2;
            int y = (frame.getHeight() - sq) / 2;
            BufferedImage cropped = new BufferedImage(sq, sq, BufferedImage.TYPE_INT_ARGB);
            Graphics2D cg = cropped.createGraphics();
            if (frontCamera) {
                cg.drawImage(frame, 0, 0, sq, sq, x + sq, y, x, y + sq, null);
            } else {
                cg.drawImage(frame, 0, 0, sq, sq, x, y, x + sq, y + sq, null);
            }
            cg.dispose();
            capturedPhoto = cropped;
        } else {
            BufferedImage snap = new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = snap.createGraphics();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new GradientPaint(0, 0, Color.decode("#0F172A"), 512, 512, Color.decode("#1E293B")));
            g2.fillRect(0, 0, 512, 512);
            g2.dispose();
            capturedPhoto = snap;
        }
        isNoPhoto = false;
        openPostCapture(true);
    }

    private void pickFromGallery() {
        JFileChooser ch = new JFileChooser();
        ch.setDialogTitle("Chọn ảnh hóa đơn từ máy tính");
        ch.setFileFilter(new FileNameExtensionFilter("Hình ảnh (PNG, JPG)", "png", "jpg", "jpeg", "webp"));
        if (ch.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        stopLiveCamera();
        try {
            File f = ch.getSelectedFile();
            BufferedImage img = ImageIO.read(f);
            if (img == null) {
                JOptionPane.showMessageDialog(this, "Không đọc được file ảnh này.");
                return;
            }
            capturedPhoto = img;
            isNoPhoto = false;
            openPostCapture(true);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Lỗi đọc ảnh: " + ex.getMessage());
        }
    }

    private void openPostCapture(boolean resetAmount) {
        if (resetAmount) {
            txtAmount.setText("");
            txtNote.setText("");
        }
        openDropdown = 0;
        syncPostCaptureUI();
        steps.show(this, "POST_CAPTURE");
        txtAmount.requestFocusInWindow();
    }

    // ==================== STEP 2: POST CAPTURE (activity_post_capture.xml) ====================

    private JPanel buildPostCaptureView() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Color.BLACK);
        root.setBorder(new EmptyBorder(16, 18, 20, 18));

        // Top Bar: "Hủy" (#26272B, radius 20dp)
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);
        topBar.setBorder(new EmptyBorder(2, 0, 10, 0));
        Theme.RoundButton btnCancel = new Theme.RoundButton("Hủy", 36, Color.decode("#26272B"), Color.WHITE, null);
        btnCancel.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnCancel.setBorder(new EmptyBorder(8, 22, 8, 22));
        btnCancel.addActionListener(e -> { stopLiveCamera(); onCancel.run(); });
        topBar.add(btnCancel, BorderLayout.WEST);
        root.add(topBar, BorderLayout.NORTH);

        // Center: Square Photo/Category Card + Category & Wallet Pills + Inline Dropdown OR Toggle/Date
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));

        postCard = new PostCaptureCard();
        postCard.setPreferredSize(new Dimension(376, 355));
        postCard.setMaximumSize(new Dimension(396, 360));
        postCard.setAlignmentX(Component.CENTER_ALIGNMENT);
        center.add(postCard);
        center.add(Box.createVerticalStrut(14));

        // Row 1: Category Pill + Wallet Pill (Translucent Root Color Pill, no ugly border!)
        JPanel catWalletRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        catWalletRow.setOpaque(false);
        catWalletRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));

        btnCatPill = new TranslucentPillButton("Ăn uống");
        btnCatPill.addActionListener(e -> toggleDropdown(1));

        btnWalletPill = new TranslucentPillButton("Wallet");
        btnWalletPill.addActionListener(e -> toggleDropdown(2));

        catWalletRow.add(btnCatPill);
        catWalletRow.add(btnWalletPill);
        center.add(catWalletRow);

        // Inline Dark Rounded Dropdown Container (#202024, radius 20dp - matches activity_post_capture.xml!)
        dropdownContainer = new JPanel(new BorderLayout());
        dropdownContainer.setOpaque(false);
        dropdownContainer.setBorder(new EmptyBorder(8, 12, 0, 12));
        dropdownContainer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 185));

        Theme.RoundPanel darkCard = new Theme.RoundPanel(new BorderLayout(), 36, Color.decode("#202024"), new Color(255, 255, 255, 22));
        darkCard.setBorder(new EmptyBorder(6, 6, 6, 6));
        dropdownListPanel = new JPanel();
        dropdownListPanel.setOpaque(false);
        dropdownListPanel.setLayout(new BoxLayout(dropdownListPanel, BoxLayout.Y_AXIS));

        JScrollPane dropScroll = Theme.slimScroll(dropdownListPanel);
        dropScroll.setPreferredSize(new Dimension(340, 165));
        dropScroll.setOpaque(false);
        dropScroll.getViewport().setOpaque(false);
        darkCard.add(dropScroll, BorderLayout.CENTER);
        dropdownContainer.add(darkCard, BorderLayout.CENTER);
        dropdownContainer.setVisible(false);
        center.add(dropdownContainer);

        // Toggle + Date Selector (hidden when inline dropdown is open, matching PostCaptureActivity.java!)
        toggleAndDateWrap = new JPanel();
        toggleAndDateWrap.setOpaque(false);
        toggleAndDateWrap.setLayout(new BoxLayout(toggleAndDateWrap, BoxLayout.Y_AXIS));
        toggleAndDateWrap.setBorder(new EmptyBorder(12, 0, 0, 0));

        Theme.RoundPanel toggleTrack = new Theme.RoundPanel(new FlowLayout(FlowLayout.CENTER, 4, 3), 38, Color.decode("#242429"), null);
        toggleTrack.setMaximumSize(new Dimension(88, 42));
        toggleTrack.setAlignmentX(Component.CENTER_ALIGNMENT);

        btnTypeExp = new Theme.RoundButton("", 36, Color.decode("#F43F5E"), Color.WHITE, null);
        btnTypeExp.setIcon(Theme.vectorIcon(Theme.IconKind.ARROW_OUT, Color.WHITE, 16));
        btnTypeExp.setPreferredSize(new Dimension(36, 36));
        btnTypeExp.setBorder(new EmptyBorder(0, 0, 0, 0));
        btnTypeExp.addActionListener(e -> {
            isExpense = true;
            selectedCat = defaultCategoryForMode(true);
            openDropdown = 0;
            syncPostCaptureUI();
        });

        btnTypeInc = new Theme.RoundButton("", 36, Color.decode("#242429"), Color.decode("#71717A"), null);
        btnTypeInc.setIcon(Theme.vectorIcon(Theme.IconKind.ARROW_IN, Color.decode("#71717A"), 16));
        btnTypeInc.setPreferredSize(new Dimension(36, 36));
        btnTypeInc.setBorder(new EmptyBorder(0, 0, 0, 0));
        btnTypeInc.addActionListener(e -> {
            isExpense = false;
            selectedCat = defaultCategoryForMode(false);
            openDropdown = 0;
            syncPostCaptureUI();
        });

        toggleTrack.add(btnTypeExp);
        toggleTrack.add(btnTypeInc);

        btnDatePill = new Theme.RoundButton("Hôm nay", 34, Color.decode("#27272A"), Color.WHITE, null);
        btnDatePill.setIcon(Theme.vectorIcon(Theme.IconKind.CALENDAR, Color.WHITE, 14));
        btnDatePill.setIconTextGap(8);
        btnDatePill.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnDatePill.setBorder(new EmptyBorder(7, 14, 7, 14));
        btnDatePill.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnDatePill.addActionListener(e -> pickDate());

        toggleAndDateWrap.add(toggleTrack);
        toggleAndDateWrap.add(Box.createVerticalStrut(10));
        toggleAndDateWrap.add(btnDatePill);
        center.add(toggleAndDateWrap);

        root.add(center, BorderLayout.CENTER);

        // Bottom Bar: Chia bill | Double-ring Checkmark Button (✓ #323238 / #404048) | Thêm (+)
        JPanel bottomBar = new JPanel(new GridLayout(1, 3, 8, 0));
        bottomBar.setOpaque(false);
        bottomBar.setBorder(new EmptyBorder(10, 20, 6, 20));

        shareCol = labeledActionCircle("Chia bill", Theme.IconKind.USERS, Color.decode("#27272A"), Color.WHITE, 46,
                () -> JOptionPane.showMessageDialog(this, "Chia bill đều cho bạn bè sẽ được gửi kèm ghi chú giao dịch!"));

        JPanel checkCenter = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        checkCenter.setOpaque(false);
        ApkCheckCircleButton btnConfirm = new ApkCheckCircleButton();
        btnConfirm.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { submitCurrent(false); }
        });
        checkCenter.add(btnConfirm);

        JPanel addMoreCol = labeledActionCircle("Thêm", Theme.IconKind.PLUS, Color.decode("#27272A"), Color.decode("#F43F5E"), 46,
                () -> submitCurrent(true));

        bottomBar.add(shareCol);
        bottomBar.add(checkCenter);
        bottomBar.add(addMoreCol);
        root.add(bottomBar, BorderLayout.SOUTH);

        return root;
    }

    private void toggleDropdown(int mode) {
        openDropdown = (openDropdown == mode) ? 0 : mode;
        rebuildDropdownItems();
        syncDropdownVisibility();
    }

    private void syncDropdownVisibility() {
        boolean visible = openDropdown != 0;
        dropdownContainer.setVisible(visible);
        toggleAndDateWrap.setVisible(!visible);
        btnCatPill.setChevronUp(openDropdown == 1);
        btnWalletPill.setChevronUp(openDropdown == 2);
        revalidate();
        repaint();
    }

    private void rebuildDropdownItems() {
        dropdownListPanel.removeAll();
        if (openDropdown == 1) {
            List<String> names = new ArrayList<>();
            String want = isExpense ? "EXPENSE" : "INCOME";
            for (Map<String, Object> c : categories) {
                String t = Theme.str(c.get("type"));
                if (t.isBlank() || want.equalsIgnoreCase(t)) {
                    String n = Theme.str(c.get("name"));
                    if (!names.contains(n)) names.add(n);
                }
            }
            for (String def : isExpense
                    ? List.of("Ăn uống", "Mua sắm", "Di chuyển", "Cà phê", "Giải trí", "Sức khỏe", "Giáo dục", "Khác")
                    : List.of("Lương", "Quà tặng", "Thưởng")) {
                if (!names.contains(def)) names.add(def);
            }
            for (String n : names) {
                boolean active = n.equalsIgnoreCase(selectedCat);
                Theme.IconKind ik = Theme.categoryIconKind(n, isExpense ? -1 : 1, want);
                Color col = categoryRootColor(n, isExpense);
                dropdownListPanel.add(dropdownItemRow(n, ik, col, active, () -> {
                    selectedCat = n;
                    openDropdown = 0;
                    syncPostCaptureUI();
                }));
                dropdownListPanel.add(Box.createVerticalStrut(2));
            }
        } else if (openDropdown == 2) {
            List<String> wNames = new ArrayList<>();
            for (Map<String, Object> w : wallets) {
                wNames.add(Theme.str(w.get("name")));
            }
            if (wNames.isEmpty()) wNames.addAll(List.of("Wallet", "Bank"));
            for (String w : wNames) {
                boolean active = w.equalsIgnoreCase(selectedWallet);
                boolean bank = w.toLowerCase(Locale.ROOT).contains("bank");
                Theme.IconKind ik = bank ? Theme.IconKind.BANK : Theme.IconKind.CASH;
                Color col = bank ? Color.decode("#0284C7") : Color.decode("#22C55E");
                dropdownListPanel.add(dropdownItemRow(w, ik, col, active, () -> {
                    selectedWallet = w;
                    openDropdown = 0;
                    syncPostCaptureUI();
                }));
                dropdownListPanel.add(Box.createVerticalStrut(2));
            }
        }
        dropdownListPanel.revalidate();
        dropdownListPanel.repaint();
    }

    private JPanel dropdownItemRow(String label, Theme.IconKind ik, Color icColor, boolean selected, Runnable onSelect) {
        Theme.RoundPanel row = new Theme.RoundPanel(new BorderLayout(12, 0), 22,
                selected ? Color.decode("#1B3D28") : null, null);
        row.setBorder(new EmptyBorder(10, 14, 10, 14));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        row.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        JLabel ic = new JLabel(Theme.vectorIcon(ik, icColor, 18));
        JLabel txt = new JLabel(label);
        txt.setFont(new Font("Segoe UI", selected ? Font.BOLD : Font.PLAIN, 13));
        txt.setForeground(Color.WHITE);

        row.add(ic, BorderLayout.WEST);
        row.add(txt, BorderLayout.CENTER);
        if (selected) {
            row.add(new JLabel(Theme.vectorIcon(Theme.IconKind.CHECK, Color.decode("#22C55E"), 17)), BorderLayout.EAST);
        }
        row.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) {
                if (!selected) row.setFill(new Color(255, 255, 255, 18));
            }
            @Override public void mouseExited(MouseEvent e) {
                if (!selected) row.setFill(null);
            }
            @Override public void mouseClicked(MouseEvent e) { onSelect.run(); }
        });
        return row;
    }

    private void syncPostCaptureUI() {
        Color catColor = categoryRootColor(selectedCat, isExpense);
        Theme.IconKind catIcon = Theme.categoryIconKind(selectedCat, isExpense ? -1 : 1, isExpense ? "EXPENSE" : "INCOME");

        btnCatPill.update(selectedCat, catIcon, catColor);

        boolean bank = selectedWallet.toLowerCase(Locale.ROOT).contains("bank");
        btnWalletPill.update(selectedWallet, bank ? Theme.IconKind.BANK : Theme.IconKind.CASH,
                bank ? Color.decode("#0369A1") : Color.decode("#166534"));

        if (isExpense) {
            lblAmountSign.setText("-");
            lblAmountSign.setForeground(Color.decode("#F43F5E"));
            glassAmountBox.setColors(new Color(77, 27, 40, 165), new Color(51, 16, 25, 190));
            btnTypeExp.setStyle(Color.decode("#F43F5E"), Color.WHITE, null);
            btnTypeExp.setIcon(Theme.vectorIcon(Theme.IconKind.ARROW_OUT, Color.WHITE, 16));
            btnTypeInc.setStyle(Color.decode("#242429"), Color.decode("#71717A"), null);
            btnTypeInc.setIcon(Theme.vectorIcon(Theme.IconKind.ARROW_IN, Color.decode("#71717A"), 16));
            shareCol.setVisible(true);
        } else {
            lblAmountSign.setText("+");
            lblAmountSign.setForeground(Color.decode("#22C55E"));
            glassAmountBox.setColors(new Color(24, 64, 36, 165), new Color(15, 41, 22, 190));
            btnTypeInc.setStyle(Color.decode("#22C55E"), Color.WHITE, null);
            btnTypeInc.setIcon(Theme.vectorIcon(Theme.IconKind.ARROW_IN, Color.WHITE, 16));
            btnTypeExp.setStyle(Color.decode("#242429"), Color.decode("#71717A"), null);
            btnTypeExp.setIcon(Theme.vectorIcon(Theme.IconKind.ARROW_OUT, Color.decode("#71717A"), 16));
            shareCol.setVisible(false);
        }

        LocalDate today = LocalDate.now(VN_ZONE);
        if (selectedDate.equals(today)) btnDatePill.setText("Hôm nay");
        else if (selectedDate.equals(today.minusDays(1))) btnDatePill.setText("Hôm qua");
        else btnDatePill.setText(selectedDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));

        postCard.updateState(catIcon, catColor);
        syncDropdownVisibility();
    }

    private void pickDate() {
        LocalDate picked = RootSheetDialog.showDatePickerSheet(this, selectedDate);
        if (picked != null) {
            selectedDate = picked;
            syncPostCaptureUI();
        }
    }

    private void submitCurrent(boolean addMore) {
        double decAmt = Theme.dbl(txtAmount.getText());
        long rawAmt = Math.round(decAmt);
        if (decAmt <= 0 || rawAmt <= 0) {
            JOptionPane.showMessageDialog(this, "Vui lòng nhập số tiền (> 0 đ)");
            txtAmount.requestFocusInWindow();
            return;
        }
        String note = txtNote.getText().trim();
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("id", "desk_" + UUID.randomUUID());
        req.put("title", note.isEmpty() ? selectedCat : note);
        req.put("category", selectedCat);
        req.put("wallet", selectedWallet);
        req.put("type", isExpense ? "EXPENSE" : "INCOME");
        req.put("amount", isExpense ? -Math.abs(rawAmt) : Math.abs(rawAmt));
        DesktopLocationHelper.GeoPoint geo = DesktopLocationHelper.getCurrentLocation();
        req.put("date", selectedDate.toString());
        req.put("time", LocalTime.now(VN_ZONE).format(DateTimeFormatter.ofPattern("HH:mm")));
        req.put("latitude", geo.lat);
        req.put("longitude", geo.lng);
        req.put("locationName", geo.areaName);
        req.put("note", note);
        onSaveTx.accept(req, addMore);
        if (addMore) {
            txtAmount.setText("");
            txtNote.setText("");
            txtAmount.requestFocusInWindow();
        }
    }

    private void openBatchInputDialog() {
        stopLiveCamera();
        batchWallet = selectedWallet;
        if (batchTextArea != null) batchTextArea.setText("");
        syncBatchSelectors();
        parseAndRenderBatch();
        steps.show(this, "BATCH_INPUT");
        if (batchTextArea != null) batchTextArea.requestFocusInWindow();
    }

    private JPanel buildBatchInputView() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(Color.decode("#09090B"));
        root.setBorder(new EmptyBorder(16, 16, 18, 16));

        // Top Bar: "Hủy" pill left + "Nhập hàng loạt" title centered
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setOpaque(false);
        topBar.setBorder(new EmptyBorder(2, 0, 12, 0));
        Theme.RoundButton btnCancelB = new Theme.RoundButton("Hủy", 36, Color.decode("#27272A"), Color.WHITE, null);
        btnCancelB.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btnCancelB.setBorder(new EmptyBorder(7, 18, 7, 18));
        btnCancelB.addActionListener(e -> {
            steps.show(this, "CAMERA");
            startLiveCamera();
        });
        JLabel title = new JLabel("Nhập hàng loạt", SwingConstants.CENTER);
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        title.setForeground(Color.WHITE);
        JPanel spacerR = new JPanel(); spacerR.setOpaque(false); spacerR.setPreferredSize(new Dimension(68, 28));
        topBar.add(btnCancelB, BorderLayout.WEST);
        topBar.add(title, BorderLayout.CENTER);
        topBar.add(spacerR, BorderLayout.EAST);
        root.add(topBar, BorderLayout.NORTH);

        // Scrollable Middle: Filter Pills + Dark Input Card + Preview List
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        filterRow.setOpaque(false);
        filterRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        filterRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        btnBatchDatePill = new Theme.RoundButton("Hôm nay", 32, Color.decode("#27272A"), Color.WHITE, null);
        btnBatchDatePill.setIcon(Theme.vectorIcon(Theme.IconKind.CALENDAR, Color.WHITE, 14));
        btnBatchDatePill.setIconTextGap(7);
        btnBatchDatePill.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnBatchDatePill.setBorder(new EmptyBorder(7, 14, 7, 14));
        btnBatchDatePill.addActionListener(e -> {
            LocalDate d = RootSheetDialog.showDatePickerSheet(btnBatchDatePill, selectedDate);
            if (d != null) {
                selectedDate = d;
                syncBatchSelectors();
                parseAndRenderBatch();
            }
        });

        btnBatchWalletPill = new Theme.RoundButton("Wallet", 32, Color.decode("#166534"), Color.WHITE, null);
        btnBatchWalletPill.setIcon(Theme.vectorIcon(Theme.IconKind.CASH, Color.WHITE, 14));
        btnBatchWalletPill.setIconTextGap(7);
        btnBatchWalletPill.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btnBatchWalletPill.setBorder(new EmptyBorder(7, 14, 7, 14));
        btnBatchWalletPill.addActionListener(e -> cycleBatchWallet());

        filterRow.add(btnBatchDatePill);
        filterRow.add(btnBatchWalletPill);
        stack.add(filterRow);
        stack.add(Box.createVerticalStrut(12));

        // Dark Input Card (#18181B, radius 22)
        Theme.RoundPanel inputCard = new Theme.RoundPanel(new BorderLayout(0, 12), 28, Color.decode("#18181B"), Color.decode("#27272A"));
        inputCard.setBorder(new EmptyBorder(14, 14, 14, 14));
        inputCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        inputCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 175));

        batchTextArea = new JTextArea(4, 24) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (getText().isEmpty()) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                    g2.setColor(Color.decode("#52525B"));
                    g2.setFont(getFont());
                    g2.drawString("cà phê 35k", 2, 18);
                    g2.drawString("ăn sáng 50k", 2, 42);
                    g2.drawString("tiền lương 5tr", 2, 66);
                    g2.dispose();
                }
            }
        };
        batchTextArea.setOpaque(false);
        batchTextArea.setForeground(Color.WHITE);
        batchTextArea.setCaretColor(Color.WHITE);
        batchTextArea.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        batchTextArea.setLineWrap(true);
        batchTextArea.setWrapStyleWord(true);
        batchTextArea.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { parseAndRenderBatch(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { parseAndRenderBatch(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { parseAndRenderBatch(); }
        });

        JScrollPane areaScroll = Theme.slimScroll(batchTextArea);
        areaScroll.setOpaque(false);
        areaScroll.getViewport().setOpaque(false);
        areaScroll.setPreferredSize(new Dimension(340, 102));

        JPanel chipsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        chipsRow.setOpaque(false);
        Theme.RoundButton btnPaste = darkChipBtn("Dán");
        btnPaste.addActionListener(e -> pasteClipboardToBatch());
        Theme.RoundButton btnEx1 = darkChipBtn("35.5k = 35,500");
        btnEx1.addActionListener(e -> appendBatchLine("cà phê 35.5k"));
        Theme.RoundButton btnEx2 = darkChipBtn("1tr2 = 1,200,000");
        btnEx2.addActionListener(e -> appendBatchLine("mua sắm 1tr2"));
        chipsRow.add(btnPaste);
        chipsRow.add(btnEx1);
        chipsRow.add(btnEx2);

        inputCard.add(areaScroll, BorderLayout.CENTER);
        inputCard.add(chipsRow, BorderLayout.SOUTH);
        stack.add(inputCard);
        stack.add(Box.createVerticalStrut(16));

        // Preview Header Row
        JPanel prevHead = new JPanel(new BorderLayout());
        prevHead.setOpaque(false);
        prevHead.setAlignmentX(Component.LEFT_ALIGNMENT);
        prevHead.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));

        JPanel prevLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        prevLeft.setOpaque(false);
        JLabel prevTitle = new JLabel("Xem trước");
        prevTitle.setFont(new Font("Segoe UI", Font.BOLD, 15));
        prevTitle.setForeground(Color.WHITE);

        lblBatchCountBadge = new JLabel("0", SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Color.decode("#3B82F6"));
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        lblBatchCountBadge.setPreferredSize(new Dimension(22, 22));
        lblBatchCountBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        lblBatchCountBadge.setForeground(Color.WHITE);
        prevLeft.add(prevTitle);
        prevLeft.add(lblBatchCountBadge);

        JLabel prevHint = new JLabel("Tự động phân loại");
        prevHint.setFont(Theme.FONT_SMALL);
        prevHint.setForeground(Color.decode("#71717A"));
        prevHead.add(prevLeft, BorderLayout.WEST);
        prevHead.add(prevHint, BorderLayout.EAST);
        stack.add(prevHead);
        stack.add(Box.createVerticalStrut(10));

        batchPreviewList = new JPanel();
        batchPreviewList.setOpaque(false);
        batchPreviewList.setLayout(new BoxLayout(batchPreviewList, BoxLayout.Y_AXIS));
        batchPreviewList.setAlignmentX(Component.LEFT_ALIGNMENT);
        stack.add(batchPreviewList);

        JScrollPane midScroll = Theme.slimScroll(stack);
        midScroll.setOpaque(false);
        midScroll.getViewport().setOpaque(false);
        root.add(midScroll, BorderLayout.CENTER);

        // Sticky Bottom Summary + Gradient Save Pill
        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setBorder(new EmptyBorder(10, 0, 2, 0));

        JPanel totalsRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 24, 0));
        totalsRow.setOpaque(false);
        lblBatchExpTotal = new JLabel("0đ", Theme.circleBadgeIcon(Theme.IconKind.ARROW_OUT, Color.decode("#4C0519"), Color.decode("#F43F5E"), 18), SwingConstants.LEFT);
        lblBatchExpTotal.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblBatchExpTotal.setForeground(Color.decode("#F43F5E"));
        lblBatchExpTotal.setIconTextGap(6);

        lblBatchIncTotal = new JLabel("+0đ", Theme.circleBadgeIcon(Theme.IconKind.ARROW_IN, Color.decode("#064E3B"), Color.decode("#22C55E"), 18), SwingConstants.LEFT);
        lblBatchIncTotal.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblBatchIncTotal.setForeground(Color.decode("#22C55E"));
        lblBatchIncTotal.setIconTextGap(6);
        totalsRow.add(lblBatchExpTotal);
        totalsRow.add(lblBatchIncTotal);

        btnBatchSave = new BatchGradientSaveBtn();
        btnBatchSave.setAlignmentX(Component.CENTER_ALIGNMENT);
        btnBatchSave.setMaximumSize(new Dimension(Integer.MAX_VALUE, 50));
        btnBatchSave.addActionListener(e -> {
            if (batchParsedItems.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Vui lòng nhập ít nhất 1 dòng có số tiền (VD: cà phê 35k)");
                return;
            }
            onSaveBatch.accept(new ArrayList<>(batchParsedItems));
        });

        bottom.add(totalsRow);
        bottom.add(Box.createVerticalStrut(12));
        bottom.add(btnBatchSave);
        root.add(bottom, BorderLayout.SOUTH);

        return root;
    }

    private Theme.RoundButton darkChipBtn(String text) {
        Theme.RoundButton b = new Theme.RoundButton(text, 16, Color.decode("#27272A"), Color.decode("#A1A1AA"), null);
        b.setFont(new Font("Segoe UI", Font.BOLD, 11));
        b.setBorder(new EmptyBorder(6, 11, 6, 11));
        return b;
    }

    private void syncBatchSelectors() {
        LocalDate today = LocalDate.now(VN_ZONE);
        if (selectedDate.equals(today)) btnBatchDatePill.setText("Hôm nay");
        else if (selectedDate.equals(today.minusDays(1))) btnBatchDatePill.setText("Hôm qua");
        else btnBatchDatePill.setText(selectedDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));

        boolean bank = batchWallet.toLowerCase(Locale.ROOT).contains("bank");
        btnBatchWalletPill.setText(batchWallet);
        btnBatchWalletPill.setIcon(Theme.vectorIcon(bank ? Theme.IconKind.BANK : Theme.IconKind.CASH, Color.WHITE, 14));
        btnBatchWalletPill.setStyle(bank ? Color.decode("#0369A1") : Color.decode("#166534"), Color.WHITE, null);
    }

    private void cycleBatchWallet() {
        List<String> wNames = new ArrayList<>();
        for (Map<String, Object> w : wallets) wNames.add(Theme.str(w.get("name")));
        if (wNames.isEmpty()) wNames.addAll(List.of("Wallet", "Bank"));
        int idx = wNames.indexOf(batchWallet);
        batchWallet = wNames.get((idx + 1) % wNames.size());
        syncBatchSelectors();
        parseAndRenderBatch();
    }

    private void pasteClipboardToBatch() {
        try {
            var cb = Toolkit.getDefaultToolkit().getSystemClipboard();
            String s = (String) cb.getData(java.awt.datatransfer.DataFlavor.stringFlavor);
            if (s != null && !s.isBlank()) appendBatchLine(s.trim());
        } catch (Exception ignored) {}
    }

    private void appendBatchLine(String line) {
        String cur = batchTextArea.getText();
        if (!cur.isEmpty() && !cur.endsWith("\n")) cur += "\n";
        batchTextArea.setText(cur + line);
        batchTextArea.requestFocusInWindow();
    }

    private void parseAndRenderBatch() {
        batchParsedItems.clear();
        batchPreviewList.removeAll();
        long expTotal = 0L;
        long incTotal = 0L;

        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(
                "(?iu)(\\d+(?:[.,]\\d+)?(?:k|nghìn|nghin|ng|tr|triệu|trieu|m|củ|cu|lít|lit)?|\\d+tr\\d+|\\d+m\\d+)\\b");

        String raw = batchTextArea != null ? batchTextArea.getText() : "";
        for (String rawLine : raw.split("\\R+")) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;

            var matcher = pattern.matcher(line);
            String amountStr = "";
            int startPos = -1, endPos = -1;
            while (matcher.find()) {
                amountStr = matcher.group(1);
                startPos = matcher.start();
                endPos = matcher.end();
            }
            if (amountStr.isEmpty()) continue;

            long amt = parseBatchAmount(amountStr);
            if (amt <= 0) continue;

            String title = line.substring(0, startPos).trim();
            if (title.isEmpty()) title = line.substring(endPos).trim();
            if (title.isEmpty()) title = "Giao dịch";

            String low = title.toLowerCase(Locale.ROOT);
            boolean inc = false;
            String cat = "Khác";
            Color catCol = Color.decode("#4B5563");

            if (low.contains("lương") || low.contains("luong") || low.contains("thưởng") || low.contains("thuong")
                    || low.contains("thu nhập") || low.contains("thu nhap") || low.contains("tiền vào")
                    || low.contains("tien vao") || low.contains("bán") || low.contains("ban")) {
                inc = true;
                cat = "Lương";
                catCol = Color.decode("#15803D");
            } else if (low.contains("cà phê") || low.contains("ca phe") || low.contains("cafe") || low.contains("coffee")) {
                cat = "Cà phê";
                catCol = Color.decode("#78350F");
            } else if (low.contains("ăn") || low.contains("an ") || low.contains("sáng") || low.contains("sang")
                    || low.contains("trưa") || low.contains("trua") || low.contains("tối") || low.contains("toi")
                    || low.contains("bún") || low.contains("bun") || low.contains("phở") || low.contains("pho")
                    || low.contains("cơm") || low.contains("com")) {
                cat = "Ăn uống";
                catCol = Color.decode("#16A34A");
            } else if (low.contains("mua") || low.contains("shopping") || low.contains("áo") || low.contains("ao")
                    || low.contains("quần") || low.contains("quan")) {
                cat = "Mua sắm";
                catCol = Color.decode("#BE185D");
            } else if (low.contains("xăng") || low.contains("xang") || low.contains("xe")
                    || low.contains("grab") || low.contains("taxi")) {
                cat = "Di chuyển";
                catCol = Color.decode("#D97706");
            }

            if (inc) incTotal += amt;
            else expTotal += amt;

            DesktopLocationHelper.GeoPoint geo = DesktopLocationHelper.getCurrentLocation();
            Map<String, Object> req = new LinkedHashMap<>();
            req.put("id", "desk_" + UUID.randomUUID());
            req.put("title", title);
            req.put("category", cat);
            req.put("wallet", batchWallet);
            req.put("type", inc ? "INCOME" : "EXPENSE");
            req.put("amount", inc ? amt : -amt);
            req.put("date", selectedDate.toString());
            req.put("time", LocalTime.now(VN_ZONE).format(DateTimeFormatter.ofPattern("HH:mm")));
            req.put("latitude", geo.lat);
            req.put("longitude", geo.lng);
            req.put("locationName", geo.areaName);
            req.put("note", "Nhập hàng loạt");
            batchParsedItems.add(req);

            Theme.RoundPanel item = new Theme.RoundPanel(new BorderLayout(12, 0), 20, Color.decode("#18181B"), Color.decode("#27272A"));
            item.setBorder(new EmptyBorder(10, 12, 10, 14));
            item.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            item.setAlignmentX(Component.LEFT_ALIGNMENT);

            JLabel ic = new JLabel(Theme.circleBadgeIcon(
                    Theme.categoryIconKind(cat, inc ? 1 : -1, inc ? "INCOME" : "EXPENSE"),
                    catCol, Color.WHITE, 40));

            JPanel mid = new JPanel();
            mid.setOpaque(false);
            mid.setLayout(new BoxLayout(mid, BoxLayout.Y_AXIS));
            JLabel t = new JLabel(title);
            t.setFont(new Font("Segoe UI", Font.BOLD, 14));
            t.setForeground(Color.WHITE);
            JLabel sub = new JLabel(cat + " · " + batchWallet);
            sub.setFont(new Font("Segoe UI", Font.PLAIN, 12));
            sub.setForeground(Color.decode("#A1A1AA"));
            mid.add(t);
            mid.add(sub);

            JLabel val = new JLabel(Theme.formatSignedMoney(inc ? amt : -amt));
            val.setFont(new Font("Segoe UI", Font.BOLD, 14));
            val.setForeground(inc ? Color.decode("#22C55E") : Color.decode("#F43F5E"));

            item.add(ic, BorderLayout.WEST);
            item.add(mid, BorderLayout.CENTER);
            item.add(val, BorderLayout.EAST);
            batchPreviewList.add(item);
            batchPreviewList.add(Box.createVerticalStrut(8));
        }

        if (batchParsedItems.isEmpty()) {
            JLabel empty = new JLabel("Gõ giao dịch ở trên (VD: 45k, cà phê 35.5k) để tính ngay", SwingConstants.CENTER);
            empty.setFont(Theme.FONT_SMALL);
            empty.setForeground(Color.decode("#52525B"));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            empty.setBorder(new EmptyBorder(24, 10, 24, 10));
            batchPreviewList.add(empty);
        }

        lblBatchCountBadge.setText(String.valueOf(batchParsedItems.size()));
        lblBatchExpTotal.setText("-" + Theme.formatMoney(expTotal));
        lblBatchIncTotal.setText("+" + Theme.formatMoney(incTotal));
        btnBatchSave.setLabelCount(batchParsedItems.size());

        batchPreviewList.revalidate();
        batchPreviewList.repaint();
    }

    private long parseBatchAmount(String raw) {
        try {
            String lower = raw.toLowerCase(Locale.ROOT).trim();

            // 1tr2 hoặc 1m2 -> 1,200,000 (chuẩn BatchInputActivity.java)
            if ((lower.contains("tr") && !lower.endsWith("tr")) || (lower.contains("m") && !lower.endsWith("m"))) {
                String sep = lower.contains("tr") ? "tr" : "m";
                String[] parts = lower.split(sep);
                if (parts.length == 2) {
                    double millions = Double.parseDouble(parts[0].replace(",", "."));
                    double fraction = Double.parseDouble(parts[1].replace(",", "."));
                    return Math.round((millions * 1_000_000) + (fraction * 100_000));
                }
            }

            // Hàng triệu: 2tr, 2m, 2 triệu, 2 củ -> 2,000,000
            if (lower.endsWith("tr") || lower.endsWith("triệu") || lower.endsWith("trieu")
                    || lower.endsWith("m") || lower.endsWith("củ") || lower.endsWith("cu")) {
                String num = lower.replaceAll("[^0-9.,]", "").replace(",", ".");
                return Math.round(Double.parseDouble(num) * 1_000_000);
            }

            // Hàng lít: 2 lít -> 200,000
            if (lower.endsWith("lít") || lower.endsWith("lit")) {
                String num = lower.replaceAll("[^0-9.,]", "").replace(",", ".");
                return Math.round(Double.parseDouble(num) * 100_000);
            }

            // Hàng nghìn: 45k, 35.5k, 35nghìn, 35ng -> 45,000 / 35,500
            if (lower.endsWith("k") || lower.endsWith("nghìn") || lower.endsWith("nghin") || lower.endsWith("ng")) {
                String num = lower.replaceAll("[^0-9.,]", "").replace(",", ".");
                return Math.round(Double.parseDouble(num) * 1_000);
            }

            // Số thuần: 35 -> 35,000đ; 35000 -> 35,000đ
            String clean = lower.replace(".", "").replace(",", "");
            double val = Double.parseDouble(clean);
            if (val < 1000) return Math.round(val * 1_000);
            return Math.round(val);
        } catch (Exception e) {
            return 0L;
        }
    }

    /** Triple gradient button #60A5FA -> #818CF8 -> #D946EF matching bg_button_gradient_batch_save.xml */
    private static class BatchGradientSaveBtn extends JButton {
        BatchGradientSaveBtn() {
            super("Lưu giao dịch");
            setForeground(Color.WHITE);
            setFont(new Font("Segoe UI", Font.BOLD, 15));
            setIcon(Theme.vectorIcon(Theme.IconKind.CHECK, Color.WHITE, 18));
            setIconTextGap(8);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(360, 50));
        }

        void setLabelCount(int n) {
            setText(n > 0 ? ("Lưu " + n + " giao dịch") : "Lưu giao dịch");
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            LinearGradientPaint lgp = new LinearGradientPaint(0, 0, w, 0,
                    new float[]{0f, 0.5f, 1f},
                    new Color[]{Color.decode("#60A5FA"), Color.decode("#818CF8"), Color.decode("#D946EF")});
            g2.setPaint(lgp);
            g2.fillRoundRect(0, 0, w - 1, h - 1, 46, 46);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // ==================== CUSTOM RENDERED APK WIDGETS ====================

    private class ViewfinderCanvas extends JPanel {
        ViewfinderCanvas() { setOpaque(false); }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int w = getWidth(), h = getHeight();
            Shape clip = new RoundRectangle2D.Float(0, 0, w, h, 44, 44);
            g2.setClip(clip);

            // Live Webcam Stream scaled by .5x / 1x / 2x zoom!
            BufferedImage frame = liveFrame;
            if (frame != null) {
                double zoomScale = zoomIndex == 0 ? 1.0 : (zoomIndex == 1 ? 1.2 : 1.7);
                int iw = frame.getWidth(), ih = frame.getHeight();
                double baseScale = Math.max((double) w / iw, (double) h / ih) * zoomScale;
                int dw = (int) Math.round(iw * baseScale);
                int dh = (int) Math.round(ih * baseScale);
                int dx = (w - dw) / 2;
                int dy = (h - dh) / 2;
                if (frontCamera) {
                    g2.drawImage(frame, dx + dw, dy, -dw, dh, null);
                } else {
                    g2.drawImage(frame, dx, dy, dw, dh, null);
                }
                if (flashMode == 1) {
                    g2.setColor(new Color(255, 250, 220, 45));
                    g2.fillRect(0, 0, w, h);
                }
            } else {
                g2.setColor(Color.decode("#121316"));
                g2.fillRect(0, 0, w, h);
                g2.setColor(new Color(255, 255, 255, 160));
                g2.setFont(new Font("Segoe UI", Font.PLAIN, 13));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(cameraStatusText, (w - fm.stringWidth(cameraStatusText)) / 2, h / 2);
            }

            // Subtle vignette + focus brackets
            int rSize = zoomIndex == 0 ? 185 : (zoomIndex == 1 ? 132 : 96);
            int rx = (w - rSize) / 2, ry = (h - rSize) / 2;
            g2.setColor(new Color(255, 255, 255, 110));
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int len = 14;
            g2.drawLine(rx, ry, rx + len, ry); g2.drawLine(rx, ry, rx, ry + len);
            g2.drawLine(rx + rSize - len, ry, rx + rSize, ry); g2.drawLine(rx + rSize, ry, rx + rSize, ry + len);
            g2.drawLine(rx, ry + rSize, rx + len, ry + rSize); g2.drawLine(rx, ry + rSize - len, rx, ry + rSize);
            g2.drawLine(rx + rSize - len, ry + rSize, rx + rSize, ry + rSize); g2.drawLine(rx + rSize, ry + rSize - len, rx + rSize, ry + rSize);

            g2.setClip(null);
            g2.dispose();
        }
    }

    private class PostCaptureCard extends JPanel {
        private Theme.IconKind catIcon = Theme.IconKind.FOOD;
        private Color rootColor = Color.decode("#15803D");
        private final JLabel lblBigCatCircle = new JLabel();
        private final JLabel lblBigCatTitle = new JLabel("Ăn uống", SwingConstants.CENTER);
        private final JPanel noPhotoHeader = new JPanel();
        private final Theme.RoundPanel btnClosePhoto = new Theme.RoundPanel(new BorderLayout(), 40, new Color(0, 0, 0, 115), null);

        PostCaptureCard() {
            setOpaque(false);
            setLayout(new BorderLayout(0, 0));
            setBorder(new EmptyBorder(14, 14, 14, 14));

            JPanel topX = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            topX.setOpaque(false);
            btnClosePhoto.setPreferredSize(new Dimension(38, 38));
            btnClosePhoto.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btnClosePhoto.add(new JLabel(Theme.vectorIcon(Theme.IconKind.CLOSE_X, Color.WHITE, 16), SwingConstants.CENTER), BorderLayout.CENTER);
            btnClosePhoto.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    capturedPhoto = null;
                    isNoPhoto = true;
                    syncPostCaptureUI();
                }
            });
            topX.add(btnClosePhoto);

            noPhotoHeader.setOpaque(false);
            noPhotoHeader.setLayout(new BoxLayout(noPhotoHeader, BoxLayout.Y_AXIS));
            lblBigCatCircle.setAlignmentX(Component.CENTER_ALIGNMENT);
            lblBigCatTitle.setAlignmentX(Component.CENTER_ALIGNMENT);
            lblBigCatTitle.setFont(new Font("Segoe UI", Font.BOLD, 17));
            lblBigCatTitle.setForeground(Color.WHITE);
            noPhotoHeader.add(Box.createVerticalStrut(22));
            noPhotoHeader.add(lblBigCatCircle);
            noPhotoHeader.add(Box.createVerticalStrut(10));
            noPhotoHeader.add(lblBigCatTitle);

            glassAmountBox = new GlassGradientBox();
            glassAmountBox.setLayout(new BoxLayout(glassAmountBox, BoxLayout.Y_AXIS));
            glassAmountBox.setBorder(new EmptyBorder(12, 16, 12, 16));

            JPanel amtRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
            amtRow.setOpaque(false);
            lblAmountSign = new JLabel("-");
            lblAmountSign.setFont(new Font("Segoe UI", Font.BOLD, 30));
            lblAmountSign.setForeground(Color.decode("#F43F5E"));

            txtAmount = new JTextField(6) {
                @Override protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    if (getText().isEmpty()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                        g2.setColor(new Color(255, 255, 255, 200));
                        g2.setFont(getFont());
                        FontMetrics fm = g2.getFontMetrics();
                        String z = "0";
                        g2.drawString(z, (getWidth() - fm.stringWidth(z)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                        g2.dispose();
                    }
                }
            };
            txtAmount.setHorizontalAlignment(SwingConstants.CENTER);
            txtAmount.setOpaque(false);
            txtAmount.setBorder(null);
            txtAmount.setCaretColor(Color.WHITE);
            txtAmount.setForeground(Color.WHITE);
            txtAmount.setFont(new Font("Segoe UI", Font.BOLD, 30));
            Theme.installDecimalMoneyFormatter(txtAmount);

            JLabel lblDong = new JLabel("đ");
            lblDong.setFont(new Font("Segoe UI", Font.BOLD, 21));
            lblDong.setForeground(Color.WHITE);

            amtRow.add(lblAmountSign);
            amtRow.add(txtAmount);
            amtRow.add(lblDong);

            Theme.RoundPanel notePill = new Theme.RoundPanel(new BorderLayout(8, 0), 34, new Color(255, 255, 255, 46), null);
            notePill.setBorder(new EmptyBorder(7, 14, 7, 14));
            notePill.add(new JLabel(Theme.vectorIcon(Theme.IconKind.EDIT_PEN, Color.decode("#E4E4E7"), 14)), BorderLayout.WEST);

            txtNote = new JTextField() {
                @Override protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    if (getText().isEmpty() && !isFocusOwner()) {
                        Graphics2D g2 = (Graphics2D) g.create();
                        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                        g2.setColor(Color.decode("#D4D4D8"));
                        g2.setFont(getFont());
                        FontMetrics fm = g2.getFontMetrics();
                        String ph = "Thêm chi tiết";
                        g2.drawString(ph, (getWidth() - fm.stringWidth(ph)) / 2, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                        g2.dispose();
                    }
                }
            };
            txtNote.setHorizontalAlignment(SwingConstants.CENTER);
            txtNote.setOpaque(false);
            txtNote.setBorder(null);
            txtNote.setCaretColor(Color.WHITE);
            txtNote.setForeground(Color.WHITE);
            txtNote.setFont(new Font("Segoe UI", Font.PLAIN, 13));
            notePill.add(txtNote, BorderLayout.CENTER);

            glassAmountBox.add(amtRow);
            glassAmountBox.add(Box.createVerticalStrut(10));
            glassAmountBox.add(notePill);

            add(topX, BorderLayout.NORTH);
            add(noPhotoHeader, BorderLayout.CENTER);
            add(glassAmountBox, BorderLayout.SOUTH);
        }

        void updateState(Theme.IconKind ik, Color col) {
            this.catIcon = ik;
            this.rootColor = col;
            btnClosePhoto.setVisible(!isNoPhoto && capturedPhoto != null);
            noPhotoHeader.setVisible(isNoPhoto || capturedPhoto == null);
            lblBigCatCircle.setIcon(Theme.circleBadgeIcon(ik, new Color(255, 255, 255, 48), Color.WHITE, 72));
            lblBigCatTitle.setText(selectedCat);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            int w = getWidth(), h = getHeight();
            g2.setClip(new RoundRectangle2D.Float(0, 0, w, h, 44, 44));

            if (!isNoPhoto && capturedPhoto != null) {
                int iw = capturedPhoto.getWidth(), ih = capturedPhoto.getHeight();
                double scale = Math.max((double) w / iw, (double) h / ih);
                int dw = (int) Math.round(iw * scale), dh = (int) Math.round(ih * scale);
                g2.drawImage(capturedPhoto, (w - dw) / 2, (h - dh) / 2, dw, dh, null);
                g2.setColor(new Color(0, 0, 0, 48));
                g2.fillRect(0, 0, w, h);
            } else {
                Color start = shiftBrightness(rootColor, 1.35f);
                Color end = shiftBrightness(rootColor, 0.55f);
                g2.setPaint(new GradientPaint(0, 0, start, w, h, end));
                g2.fillRect(0, 0, w, h);
            }
            g2.setClip(null);
            g2.dispose();
        }
    }

    /** Translucent gradient glass box matching bg_glass_amount_box_expense / income */
    private static class GlassGradientBox extends JPanel {
        private Color topC = new Color(77, 27, 40, 165);
        private Color botC = new Color(51, 16, 25, 190);
        GlassGradientBox() { setOpaque(false); }
        void setColors(Color top, Color bot) { this.topC = top; this.botC = bot; repaint(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            g2.setPaint(new GradientPaint(0, 0, topC, 0, h, botC));
            g2.fillRoundRect(0, 0, w - 1, h - 1, 44, 44);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** APK bg_camera_shutter_ring (#38BDF8 -> #EC4899) outer luminous ring + white center circle */
    private static class GradientShutterButton extends JPanel {
        GradientShutterButton() {
            setOpaque(false);
            setPreferredSize(new Dimension(76, 76));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setPaint(new GradientPaint(0, 76, Color.decode("#38BDF8"), 76, 0, Color.decode("#EC4899")));
            g2.fillOval(0, 0, 76, 76);
            g2.setColor(Color.BLACK);
            g2.fillOval(4, 4, 68, 68);
            g2.setColor(Color.WHITE);
            g2.fillOval(7, 7, 62, 62);
            g2.dispose();
        }
    }

    /** APK bg_action_circle_check (#323238 outer ring + #404048 inner circle + white check) */
    private static class ApkCheckCircleButton extends JPanel {
        ApkCheckCircleButton() {
            setOpaque(false);
            setPreferredSize(new Dimension(64, 64));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Color.decode("#323238"));
            g2.fillOval(0, 0, 64, 64);
            g2.setColor(Color.decode("#404048"));
            g2.fillOval(4, 4, 56, 56);
            Icon check = Theme.vectorIcon(Theme.IconKind.CHECK, Color.WHITE, 26);
            check.paintIcon(this, g2, (64 - 26) / 2, (64 - 26) / 2);
            g2.dispose();
        }
    }

    /** APK Translucent Root Color Pill with leading icon + text + animated chevron */
    private static class TranslucentPillButton extends JButton {
        private Color base = Color.decode("#15803D");
        private Theme.IconKind kind = Theme.IconKind.FOOD;
        private boolean chevronUp = false;

        TranslucentPillButton(String text) {
            super(text);
            setFont(new Font("Segoe UI", Font.BOLD, 13));
            setForeground(Color.WHITE);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(8, 14, 8, 28));
        }

        void update(String text, Theme.IconKind kind, Color base) {
            setText(text);
            this.kind = kind;
            this.base = base;
            setIcon(Theme.vectorIcon(kind, Color.WHITE, 15));
            setIconTextGap(8);
            repaint();
        }

        void setChevronUp(boolean up) { this.chevronUp = up; repaint(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = new Color(base.getRed(), base.getGreen(), base.getBlue(), getModel().isRollover() ? 145 : 105);
            g2.setColor(fill);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 36, 36);
            g2.setColor(Color.WHITE);
            g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            int cx = getWidth() - 16;
            int cy = getHeight() / 2;
            if (chevronUp) {
                g2.drawLine(cx - 4, cy + 2, cx, cy - 2);
                g2.drawLine(cx, cy - 2, cx + 4, cy + 2);
            } else {
                g2.drawLine(cx - 4, cy - 2, cx, cy + 2);
                g2.drawLine(cx, cy + 2, cx + 4, cy - 2);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private JPanel labeledActionCircle(String caption, Theme.IconKind ik, Color bg, Color fg, int sz, Runnable act) {
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        JLabel circle = new JLabel(Theme.circleBadgeIcon(ik, bg, fg, sz), SwingConstants.CENTER);
        circle.setAlignmentX(Component.CENTER_ALIGNMENT);
        circle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        circle.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { act.run(); }
        });
        JLabel cap = new JLabel(caption, SwingConstants.CENTER);
        cap.setAlignmentX(Component.CENTER_ALIGNMENT);
        cap.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        cap.setForeground(Color.decode("#A1A1AA"));
        col.add(circle);
        col.add(Box.createVerticalStrut(4));
        col.add(cap);
        return col;
    }

    private Color categoryRootColor(String cat, boolean expense) {
        String c = cat != null ? cat.toLowerCase(Locale.ROOT) : "";
        if (!expense) {
            if (c.contains("quà")) return Color.decode("#DB2777");
            if (c.contains("thưởng")) return Color.decode("#D97706");
            return Color.decode("#059669");
        }
        if (c.contains("ăn") || c.contains("uống")) return Color.decode("#15803D");
        if (c.contains("mua") || c.contains("sắm") || c.contains("áo")) return Color.decode("#9D174D");
        if (c.contains("xe") || c.contains("xăng") || c.contains("di chuyển")) return Color.decode("#0284C7");
        if (c.contains("cà phê")) return Color.decode("#78350F");
        if (c.contains("giải trí")) return Color.decode("#7C3AED");
        if (c.contains("sức khỏe")) return Color.decode("#DC2626");
        if (c.contains("giáo dục")) return Color.decode("#854D0E");
        return Color.decode("#475569");
    }

    private Color shiftBrightness(Color col, float factor) {
        float[] hsb = Color.RGBtoHSB(col.getRed(), col.getGreen(), col.getBlue(), null);
        hsb[2] = Math.max(0.05f, Math.min(1f, hsb[2] * factor));
        return Color.getHSBColor(hsb[0], hsb[1], hsb[2]);
    }
}
