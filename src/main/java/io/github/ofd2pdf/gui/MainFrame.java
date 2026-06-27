package io.github.ofd2pdf.gui;

import io.github.ofd2pdf.core.ConvertException;
import io.github.ofd2pdf.core.FontBootstrap;
import io.github.ofd2pdf.core.OfdToPdfConverter;
import io.github.ofd2pdf.core.OfdToPdfConverter.ProgressCallback;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.LookAndFeel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.dnd.DnDConstants;
import java.awt.dnd.DropTarget;
import java.awt.dnd.DropTargetAdapter;
import java.awt.dnd.DropTargetDropEvent;
import java.awt.event.ActionEvent;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

/**
 * OFD 转 PDF 的 Swing 图形界面。
 *
 * <p>设计原则：
 * <ul>
 *   <li>尽量在 UOS / Deepin 的 GTK 外观下协调显示；</li>
 *   <li>支持拖拽 / 选择 OFD 文件或目录；</li>
 *   <li>支持选择输出目录；</li>
 *   <li>后台 SwingWorker 转换，进度条 + 日志实时刷新。</li>
 * </ul>
 */
public class MainFrame extends JFrame {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final DefaultListModel<Path> fileModel = new DefaultListModel<>();
    private final JList<Path> fileList = new JList<>(fileModel);
    private final JTextField outputDirField = new JTextField(28);
    private final JCheckBox sameAsInputChk = new JCheckBox("输出到 OFD 所在目录", true);
    private final JProgressBar progress = new JProgressBar(0, 100);
    private final JTextArea logArea = new JTextArea(8, 50);
    private final JLabel statusLabel = new JLabel("就绪");
    private final JButton startBtn = new JButton("开始转换");
    private final JButton clearBtn = new JButton("清空列表");

    /**
     * 构造主窗口（无预加载文件）。
     */
    public MainFrame() {
        this(null);
    }

    /**
     * 构造主窗口，可预加载 OFD 文件。
     *
     * @param initFiles 初始加载的 OFD 文件路径（可为空）
     */
    public MainFrame(Path[] initFiles) {
        super("OFD 转 PDF  —  龙芯 3A6000 / UOS");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(720, 540));
        setLocationRelativeTo(null);

        buildLayout();
        attachDropTarget(fileList);
        wireEvents();

        FontBootstrap.init();
        appendLog("字体初始化完成；共扫描 " + FontBootstrap.candidateDirs().size() + " 个候选目录。");

        // 预加载文件（文件关联打开时）
        if (initFiles != null && initFiles.length > 0) {
            Path firstDir = null;
            for (Path p : initFiles) {
                if (p != null) {
                    addFile(p);
                    if (firstDir == null) {
                        firstDir = p.getParent();
                    }
                }
            }
            // 自动设置输出目录为第一个文件所在目录
            if (firstDir != null) {
                outputDirField.setText(firstDir.toString());
                sameAsInputChk.setSelected(false);
                outputDirField.setEnabled(true);
            }
            appendLog("已加载 " + initFiles.length + " 个文件（通过文件关联打开）");
            // 聚焦"开始转换"按钮
            startBtn.requestFocusInWindow();
        }
    }

    private void buildLayout() {
        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBorder(new EmptyBorder(12, 12, 12, 12));

        // ---- 顶部：标题 ----
        JLabel title = new JLabel("OFD 转 PDF", SwingConstants.LEFT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JLabel subtitle = new JLabel("基于 ofdrw，可在龙芯 3A6000 + UOS 上运行");
        subtitle.setForeground(java.awt.Color.GRAY);
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.add(title);
        header.add(subtitle);
        header.setBorder(new EmptyBorder(0, 0, 6, 0));
        root.add(header, BorderLayout.NORTH);

        // ---- 中部：文件列表 ----
        fileList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        fileList.setVisibleRowCount(8);
        fileList.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value,
                                                                    int index, boolean isSelected,
                                                                    boolean cellHasFocus) {
                Component c = super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Path) {
                    setText(((Path) value).toString());
                }
                return c;
            }
        });
        JScrollPane listScroll = new JScrollPane(fileList);
        listScroll.setBorder(BorderFactory.createTitledBorder("待转换文件（可拖拽 OFD 文件 / 目录到此处）"));

        // ---- 底部：选项 + 操作 + 进度 ----
        JPanel bottom = new JPanel(new BorderLayout(8, 8));

        JPanel opt = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;

        g.gridx = 0; g.gridy = 0;
        opt.add(new JLabel("输出目录："), g);
        g.gridx = 1; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        outputDirField.setEnabled(false);
        opt.add(outputDirField, g);
        g.gridx = 2; g.weightx = 0;
        JButton browseBtn = new JButton("浏览…");
        browseBtn.addActionListener(this::onBrowseOutput);
        opt.add(browseBtn, g);

        g.gridx = 0; g.gridy = 1; g.gridwidth = 3;
        sameAsInputChk.addActionListener(e -> {
            outputDirField.setEnabled(!sameAsInputChk.isSelected());
        });
        opt.add(sameAsInputChk, g);

        bottom.add(opt, BorderLayout.NORTH);

        // 操作按钮
        JButton addFilesBtn = new JButton("添加 OFD 文件…");
        JButton addDirBtn = new JButton("添加目录…");
        JButton removeBtn = new JButton("移除选中");
        addFilesBtn.addActionListener(e -> onAddFiles());
        addDirBtn.addActionListener(e -> onAddDir());
        removeBtn.addActionListener(e -> onRemoveSelected());
        clearBtn.addActionListener(e -> fileModel.clear());
        startBtn.addActionListener(e -> onStart());

        JPanel actions = new JPanel();
        actions.add(addFilesBtn);
        actions.add(addDirBtn);
        actions.add(removeBtn);
        actions.add(clearBtn);
        actions.add(Box.createHorizontalStrut(12));
        actions.add(startBtn);
        bottom.add(actions, BorderLayout.CENTER);

        // 进度条 + 状态
        progress.setStringPainted(true);
        progress.setString("等待开始");
        JPanel south = new JPanel(new BorderLayout(6, 6));
        south.add(progress, BorderLayout.NORTH);
        south.add(statusLabel, BorderLayout.SOUTH);
        bottom.add(south, BorderLayout.SOUTH);

        // 日志
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("日志"));
        logScroll.setPreferredSize(new Dimension(600, 140));

        // ---- 中心组合 ----
        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.add(listScroll, BorderLayout.CENTER);
        center.add(bottom, BorderLayout.SOUTH);

        root.add(center, BorderLayout.CENTER);
        root.add(logScroll, BorderLayout.SOUTH);

        setContentPane(root);
        pack();
    }

    private void wireEvents() {
        // 关闭时不再做额外处理
    }

    private void attachDropTarget(JList<Path> target) {
        new DropTarget(target, DnDConstants.ACTION_COPY_OR_MOVE, new DropTargetAdapter() {
            @Override public void drop(DropTargetDropEvent dtde) {
                try {
                    dtde.acceptDrop(DnDConstants.ACTION_COPY);
                    Transferable t = dtde.getTransferable();
                    if (!t.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        dtde.dropComplete(false);
                        return;
                    }
                    @SuppressWarnings("unchecked")
                    List<File> files = (List<File>) t.getTransferData(DataFlavor.javaFileListFlavor);
                    for (File f : files) {
                        addPath(f.toPath());
                    }
                    dtde.dropComplete(true);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(MainFrame.this,
                            "拖拽失败: " + ex.getMessage(),
                            "OFD 转 PDF", JOptionPane.ERROR_MESSAGE);
                }
            }
        });
    }

    private void addPath(Path p) {
        if (Files.isDirectory(p)) {
            try (var stream = Files.walk(p)) {
                stream
                        .filter(Files::isRegularFile)
                        .filter(x -> x.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".ofd"))
                        .forEach(this::addFile);
            } catch (Exception e) {
                appendLog("扫描目录失败: " + p + " — " + e.getMessage());
            }
        } else if (Files.isRegularFile(p)
                && p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".ofd")) {
            addFile(p);
        } else {
            appendLog("忽略非 OFD 文件: " + p);
        }
    }

    private void addFile(Path p) {
        if (!fileModel.contains(p)) {
            fileModel.addElement(p);
        }
    }

    private void onAddFiles() {
        JFileChooser fc = new JFileChooser();
        fc.setMultiSelectionEnabled(true);
        fc.setFileFilter(new FileNameExtensionFilter("OFD 文档 (*.ofd)", "ofd"));
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            for (File f : fc.getSelectedFiles()) {
                addFile(f.toPath());
            }
        }
    }

    private void onAddDir() {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            addPath(fc.getSelectedFile().toPath());
        }
    }

    private void onRemoveSelected() {
        List<Path> sel = fileList.getSelectedValuesList();
        sel.forEach(fileModel::removeElement);
    }

    private void onBrowseOutput(ActionEvent e) {
        JFileChooser fc = new JFileChooser();
        fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            outputDirField.setText(fc.getSelectedFile().getAbsolutePath());
            sameAsInputChk.setSelected(false);
            outputDirField.setEnabled(true);
        }
    }

    private void onStart() {
        if (fileModel.isEmpty()) {
            JOptionPane.showMessageDialog(this, "请先添加 OFD 文件。");
            return;
        }
        Path outDir = null;
        if (!sameAsInputChk.isSelected()) {
            String s = outputDirField.getText().trim();
            if (s.isEmpty()) {
                JOptionPane.showMessageDialog(this, "请选择输出目录，或勾选“输出到 OFD 所在目录”。");
                return;
            }
            outDir = Paths.get(s);
            if (!Files.isDirectory(outDir)) {
                JOptionPane.showMessageDialog(this, "输出目录不存在: " + outDir);
                return;
            }
        }
        startBtn.setEnabled(false);
        clearBtn.setEnabled(false);
        progress.setValue(0);
        progress.setString("准备中…");
        statusLabel.setText("正在转换 " + fileModel.size() + " 个文件");

        // 收集当前文件快照
        List<Path> snapshot = new ArrayList<>();
        for (int i = 0; i < fileModel.size(); i++) {
            snapshot.add(fileModel.get(i));
        }

        new BatchWorker(snapshot, outDir).execute();
    }

    private void appendLog(String line) {
        String t = LocalTime.now().format(TIME) + "  " + line + "\n";
        logArea.append(t);
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    // ---- 批处理 SwingWorker ----

    private class BatchWorker extends SwingWorker<Void, Event> {
        final List<Path> ofds;
        final Path outDir;
        final OfdToPdfConverter converter = new OfdToPdfConverter();

        BatchWorker(List<Path> ofds, Path outDir) {
            this.ofds = ofds;
            this.outDir = outDir;
        }

        @Override
        protected Void doInBackground() {
            int total = ofds.size();
            int done = 0;
            for (Path ofd : ofds) {
                if (isCancelled()) break;
                final int idx = done;
                Path pdf = (outDir != null
                        ? outDir.resolve(stripOfdExt(ofd.getFileName().toString()) + ".pdf")
                        : ofd.getParent().resolve(stripOfdExt(ofd.getFileName().toString()) + ".pdf"));
                publish(new Event("→ " + ofd + " → " + pdf, null));
                try {
                    converter.convert(ofd, pdf, (percent, msg) -> {
                        int overall = (int) ((idx + percent / 100.0) * 100.0 / total);
                        publish(new Event(null, new int[]{overall, percent}));
                    });
                    publish(new Event("✓ 完成: " + pdf, null));
                } catch (ConvertException e) {
                    publish(new Event("✗ 失败: " + ofd + " — " + e.getMessage(), null));
                }
                done++;
            }
            return null;
        }

        @Override
        protected void process(List<Event> chunks) {
            for (Event ev : chunks) {
                if (ev.log != null) appendLog(ev.log);
                if (ev.progress != null) {
                    progress.setValue(ev.progress[0]);
                    progress.setString("总进度 " + ev.progress[0] + " %   (当前页 " + ev.progress[1] + "%)");
                }
            }
        }

        @Override
        protected void done() {
            startBtn.setEnabled(true);
            clearBtn.setEnabled(true);
            try {
                get();
                progress.setValue(100);
                progress.setString("完成");
                statusLabel.setText("转换结束");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                statusLabel.setText("已取消");
            } catch (ExecutionException e) {
                statusLabel.setText("失败: " + e.getCause().getMessage());
            }
        }
    }

    private static class Event {
        final String log;
        final int[] progress; // [overallPercent, pagePercent]
        Event(String log, int[] progress) {
            this.log = log;
            this.progress = progress;
        }
    }

    private static String stripOfdExt(String name) {
        int dot = name.lastIndexOf('.');
        return (dot < 0) ? name : name.substring(0, dot);
    }

    /**
     * 设置 GTK 外观（UOS/Deepin 通常可用），失败则回退到系统默认。
     */
    private static void setupLookAndFeel() {
        String preferredLF = "com.sun.java.swing.plaf.gtk.GTKLookAndFeel";
        try {
            UIManager.setLookAndFeel(preferredLF);
        } catch (Throwable ignored) {
            // 保持跨平台 Metal 外观
        }
    }

    /**
     * 启动 GUI（无预加载文件）。
     */
    public static void launch() {
        launch(null);
    }

    /**
     * 启动 GUI，并预加载指定的 OFD 文件（支持文件关联打开）。
     *
     * @param initFiles 初始加载的 OFD 文件路径（可为空）
     */
    public static void launch(Path[] initFiles) {
        setupLookAndFeel();
        SwingUtilities.invokeLater(() -> {
            MainFrame f = new MainFrame(initFiles);
            f.setVisible(true);
        });
    }
}
