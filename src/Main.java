import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new CosmoMeshFrame().setVisible(true));
    }
}

class CosmoMeshFrame extends JFrame {
    private final List<MeshObject> objects = new ArrayList<>();
    private BlenderViewport viewport;

    private DefaultListModel<String> outlinerModel = new DefaultListModel<>();
    private JList<String> outlinerList;
    private JLabel statusLabel, polyStatsLabel;
    private JComboBox<String> cbMode, cbSelectType;
    private JPanel editToolsPanel;

    private JSpinner spX, spY, spZ, spRotX, spRotY, spRotZ, spScaleX, spScaleY, spScaleZ;
    private boolean updatingUI = false;
    private int objCounter = 1;
    private Vec3 lastEdgeMid = new Vec3(0, 0, 0);

    private final Color BL_DARK = new Color(36, 36, 36);
    private final Color BL_PANEL = new Color(48, 48, 48);
    private final Color BL_BORDER = new Color(28, 28, 28);
    private final Color BL_ORANGE = new Color(235, 130, 35);
    private final Color BL_TEXT = new Color(225, 225, 225);

    CosmoMeshFrame() {
        setTitle("CosmoMesh 3D v2.0 — Полигональное моделирование [Scene.cmesh]");
        setIconImage(createBlenderLogo());
        Dimension scr = Toolkit.getDefaultToolkit().getScreenSize();
        setSize(Math.min(1240, scr.width - 20), Math.min(760, scr.height - 40));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        viewport = new BlenderViewport(objects, this::syncUIFromSelection);

        add(buildTopHeader(), BorderLayout.NORTH);
        add(buildLeftToolbar(), BorderLayout.WEST);
        add(viewport, BorderLayout.CENTER);
        add(buildRightSidebar(), BorderLayout.EAST);
        add(buildStatusBar(), BorderLayout.SOUTH);

        addPrimitive("Cube");

        viewport.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_TAB, 0), "toggleTab");
        viewport.getActionMap().put("toggleTab", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                cbMode.setSelectedIndex(viewport.editMode ? 0 : 1);
            }
        });
    }

    private Image createBlenderLogo() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(BL_ORANGE); g.fillRoundRect(4, 4, 56, 56, 16, 16);
        g.setColor(Color.WHITE); g.setStroke(new BasicStroke(4f));
        g.drawOval(16, 16, 32, 32);
        g.setColor(new Color(45, 115, 210)); g.fillOval(24, 24, 16, 16);
        g.dispose();
        return img;
    }

    private JPanel buildTopHeader() {
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(BL_DARK);
        top.setBorder(new MatteBorder(0, 0, 1, 0, BL_BORDER));

        JMenuBar mb = new JMenuBar();
        mb.setBackground(BL_DARK); mb.setBorder(null);

        JMenu mFile = darkMenu("File (Файл)");
        mFile.add(darkItem("New Scene (Новая сцена)", () -> { objects.clear(); objCounter = 1; refreshOutliner(); viewport.activeObj = null; viewport.repaint(); }));
        mFile.add(darkItem("Open Scene (.CMESH)...", this::loadScene));
        mFile.add(darkItem("Save / Export As (.OBJ / .STL / .PLY / .CMESH)...", this::exportWithChoice));
        mFile.addSeparator();
        mFile.add(darkItem("Quit (Выход)", () -> System.exit(0)));

        JMenu mAdd = darkMenu("Add (Добавить Mesh)");
        for (String p : new String[]{"Plane", "Cube", "UV Sphere", "Cylinder", "Cone", "Torus"}) {
            mAdd.add(darkItem("Mesh -> " + p, () -> addPrimitive(p)));
        }

        JMenu mMesh = darkMenu("Mesh & Modifiers");
        mMesh.add(darkItem("Extrude Face (Выдавить полигон)", this::extrudeSelectedFace));
        mMesh.add(darkItem("Inset / Scale Face (Сузить полигон)", this::insetSelectedFace));
        mMesh.add(darkItem("Subdivide (Разбить полигоны на 4)", this::subdivideMesh));
        mMesh.add(darkItem("Modifier: Mirror (Зеркальная копия)", this::mirrorActiveObject));
        mMesh.addSeparator();
        mMesh.add(darkItem("Delete Object (Удалить)", this::deleteActiveObject));

        mb.add(mFile); mb.add(mAdd); mb.add(mMesh);

        JPanel modeBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        modeBar.setBackground(BL_PANEL);

        cbMode = new JComboBox<>(new String[]{"Object Mode (Объекты)", "Edit Mode (Полигоны)"});
        cbMode.setBackground(BL_DARK); cbMode.setForeground(BL_ORANGE);
        cbMode.setFont(new Font("Tahoma", Font.BOLD, 12));
        cbMode.addActionListener(e -> {
            viewport.editMode = (cbMode.getSelectedIndex() == 1);
            viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
            editToolsPanel.setVisible(viewport.editMode);
            syncUIFromSelection(); viewport.repaint();
        });

        cbSelectType = new JComboBox<>(new String[]{"Vertex (Вершины)", "Edge (Рёбра)", "Face (Полигоны)"});
        cbSelectType.setBackground(BL_DARK); cbSelectType.setForeground(BL_TEXT);
        cbSelectType.addActionListener(e -> {
            viewport.selectType = cbSelectType.getSelectedIndex();
            viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
            syncUIFromSelection(); viewport.repaint();
        });

        JToggleButton btnWire = new JToggleButton("Wireframe (Сетка)");
        btnWire.setBackground(BL_DARK); btnWire.setForeground(BL_TEXT);
        btnWire.addActionListener(e -> { viewport.wireframe = btnWire.isSelected(); viewport.repaint(); });

        editToolsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        editToolsPanel.setBackground(BL_PANEL);
        editToolsPanel.setVisible(false);
        editToolsPanel.add(cbSelectType);
        editToolsPanel.add(blenderBtn("Extrude", true, this::extrudeSelectedFace));
        editToolsPanel.add(blenderBtn("Inset", false, this::insetSelectedFace));
        editToolsPanel.add(blenderBtn("Subdivide", false, this::subdivideMesh));

        modeBar.add(cbMode);
        modeBar.add(editToolsPanel);
        modeBar.add(btnWire);
        modeBar.add(blenderBtn("Save / Export...", false, this::exportWithChoice));

        top.add(mb, BorderLayout.NORTH);
        top.add(modeBar, BorderLayout.SOUTH);
        return top;
    }
    private JPanel buildLeftToolbar() {
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBackground(BL_DARK);
        left.setPreferredSize(new Dimension(112, 0));
        left.setBorder(new MatteBorder(0, 0, 0, 1, BL_BORDER));

        left.add(sectionLbl("  Add Mesh"));
        for (String p : new String[]{"Cube", "Plane", "UV Sphere", "Cylinder", "Cone", "Torus"}) {
            JButton b = blenderBtn("+ " + p, false, () -> addPrimitive(p));
            b.setMaximumSize(new Dimension(104, 25)); b.setAlignmentX(Component.CENTER_ALIGNMENT);
            left.add(b); left.add(Box.createVerticalStrut(3));
        }

        left.add(Box.createVerticalStrut(6));
        left.add(sectionLbl("  Modifiers"));
        JButton bMir = blenderBtn("Mirror (Зеркало)", true, this::mirrorActiveObject);
        bMir.setMaximumSize(new Dimension(104, 26)); bMir.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(bMir);

        left.add(Box.createVerticalStrut(6));
        left.add(sectionLbl("  Camera View"));
        left.add(navBtn("Front (Спереди)", 0, 0));
        left.add(navBtn("Top (Сверху)", 0, 89.9));
        left.add(navBtn("Right (Справа)", 90, 0));
        left.add(navBtn("Iso (3D Вид)", 38, 26));
        return left;
    }

    private JButton navBtn(String text, double yaw, double pitch) {
        JButton b = blenderBtn(text, false, () -> { viewport.camYaw = yaw; viewport.camPitch = pitch; viewport.repaint(); });
        b.setMaximumSize(new Dimension(104, 24)); b.setAlignmentX(Component.CENTER_ALIGNMENT);
        return b;
    }

    private JPanel buildRightSidebar() {
        JPanel right = new JPanel(new BorderLayout());
        right.setPreferredSize(new Dimension(280, 0));
        right.setBackground(BL_PANEL);
        right.setBorder(new MatteBorder(0, 1, 0, 0, BL_BORDER));

        JPanel outPanel = new JPanel(new BorderLayout());
        outPanel.setBackground(BL_DARK);
        outPanel.setPreferredSize(new Dimension(0, 165));
        outPanel.add(sectionLbl("  Scene Collection (Outliner)"), BorderLayout.NORTH);

        outlinerList = new JList<>(outlinerModel);
        outlinerList.setBackground(new Color(42, 42, 42));
        outlinerList.setForeground(BL_TEXT);
        outlinerList.setSelectionBackground(BL_ORANGE);
        outlinerList.setSelectionForeground(Color.BLACK);
        outlinerList.addListSelectionListener(e -> {
            int idx = outlinerList.getSelectedIndex();
            if (idx >= 0 && idx < objects.size()) {
                viewport.activeObj = objects.get(idx);
                viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
                syncUIFromSelection(); viewport.repaint();
            }
        });
        outPanel.add(new JScrollPane(outlinerList), BorderLayout.CENTER);
        JPanel props = new JPanel();
        props.setLayout(new BoxLayout(props, BoxLayout.Y_AXIS));
        props.setBackground(BL_PANEL);
        props.setBorder(new EmptyBorder(8, 10, 8, 10));

        polyStatsLabel = new JLabel("Verts: 8 | Faces: 6");
        polyStatsLabel.setForeground(BL_ORANGE);
        polyStatsLabel.setFont(new Font("Tahoma", Font.BOLD, 11));
        polyStatsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        props.add(polyStatsLabel);
        props.add(Box.createVerticalStrut(6));

        props.add(sectionLbl("Location / Vertex / Edge (X, Y, Z)"));
        spX = propRow(props, "X:", -500, 500, 0, 1);
        spY = propRow(props, "Y:", -500, 500, 0, 1);
        spZ = propRow(props, "Z:", -500, 500, 0, 1);

        props.add(sectionLbl("Rotation (Градусы)"));
        spRotX = propRow(props, "Rot X:", -360, 360, 0, 5);
        spRotY = propRow(props, "Rot Y:", -360, 360, 0, 5);
        spRotZ = propRow(props, "Rot Z:", -360, 360, 0, 5);

        props.add(sectionLbl("Scale (Масштаб)"));
        spScaleX = propRow(props, "Scale X:", 0.1, 20.0, 1.0, 0.1);
        spScaleY = propRow(props, "Scale Y:", 0.1, 20.0, 1.0, 0.1);
        spScaleZ = propRow(props, "Scale Z:", 0.1, 20.0, 1.0, 0.1);

        props.add(sectionLbl("Material Presets (Материалы)"));
        JPanel matRow = new JPanel(new GridLayout(1, 4, 4, 0));
        matRow.setBackground(BL_PANEL);
        matRow.setMaximumSize(new Dimension(255, 24));
        matRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        matRow.add(matPresetBtn("Сталь", new Color(180, 190, 205)));
        matRow.add(matPresetBtn("Золото", new Color(235, 190, 65)));
        matRow.add(matPresetBtn("Дерево", new Color(165, 115, 70)));
        matRow.add(matPresetBtn("Стекло", new Color(110, 195, 235)));
        props.add(matRow);
        props.add(Box.createVerticalStrut(5));

        JButton btnMatColor = blenderBtn("Custom Color (Свой цвет)", false, () -> {
            if (viewport.activeObj == null) return;
            Color c = JColorChooser.showDialog(this, "Base Color", viewport.activeObj.color);
            if (c != null) { viewport.activeObj.color = c; viewport.repaint(); }
        });
        btnMatColor.setMaximumSize(new Dimension(255, 26));
        btnMatColor.setAlignmentX(Component.LEFT_ALIGNMENT);
        props.add(btnMatColor);

        right.add(outPanel, BorderLayout.NORTH);
        right.add(new JScrollPane(props), BorderLayout.CENTER);
        return right;
    }

    private JButton matPresetBtn(String name, Color c) {
        JButton b = blenderBtn(name, false, () -> {
            if (viewport.activeObj != null) { viewport.activeObj.color = c; viewport.repaint(); }
        });
        return b;
    }

    private JPanel buildStatusBar() {
        JPanel sb = new JPanel(new BorderLayout());
        sb.setBackground(BL_DARK);
        sb.setBorder(new MatteBorder(1, 0, 0, 0, BL_BORDER));
        statusLabel = new JLabel("  CosmoMesh 3D v2.0 | Tab — Edit/Object Mode | ЛКМ — выбор | Зажать мышь — вращать");
        statusLabel.setForeground(new Color(180, 180, 180));
        statusLabel.setFont(new Font("Tahoma", Font.PLAIN, 11));
        statusLabel.setPreferredSize(new Dimension(0, 22));
        sb.add(statusLabel, BorderLayout.WEST);
        return sb;
    }

    private JMenu darkMenu(String title) { JMenu m = new JMenu(title); m.setForeground(BL_TEXT); return m; }
    private JMenuItem darkItem(String title, Runnable r) { JMenuItem mi = new JMenuItem(title); mi.addActionListener(e -> r.run()); return mi; }

    private JLabel sectionLbl(String text) {
        JLabel l = new JLabel(text); l.setForeground(new Color(165, 175, 190));
        l.setFont(new Font("Tahoma", Font.BOLD, 11)); l.setBorder(new EmptyBorder(4, 0, 3, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT); return l;
    }

    private JButton blenderBtn(String text, boolean accent, Runnable act) {
        JButton b = new JButton(text);
        b.setBackground(accent ? BL_ORANGE : new Color(64, 64, 64));
        b.setForeground(accent ? Color.BLACK : BL_TEXT);
        b.setFont(new Font("Tahoma", accent ? Font.BOLD : Font.PLAIN, 11));
        b.setFocusPainted(false); b.setBorder(new LineBorder(BL_BORDER));
        b.addActionListener(e -> act.run()); return b;
    }

    private JSpinner propRow(JPanel p, String label, double min, double max, double val, double step) {
        JPanel row = new JPanel(new BorderLayout(6, 0)); row.setBackground(BL_PANEL);
        row.setMaximumSize(new Dimension(255, 24)); row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(label); l.setForeground(BL_TEXT); l.setFont(new Font("Tahoma", Font.PLAIN, 11));
        l.setPreferredSize(new Dimension(75, 22));
        JSpinner sp = new JSpinner(new SpinnerNumberModel(val, min, max, step));
        sp.addChangeListener(e -> applyUIToSelection());
        row.add(l, BorderLayout.WEST); row.add(sp, BorderLayout.CENTER); p.add(row); p.add(Box.createVerticalStrut(3));
        return sp;
    }

    private void addPrimitive(String type) {
        MeshObject obj = new MeshObject(type + "." + String.format("%03d", objCounter++), type);
        objects.add(obj); viewport.activeObj = obj;
        viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void refreshOutliner() {
        outlinerModel.clear();
        for (MeshObject o : objects) outlinerModel.addElement("  " + o.name + " [" + o.faces.size() + " poly]");
    }
    private void syncUIFromSelection() {
        MeshObject o = viewport.activeObj;
        if (o == null) return;
        updatingUI = true;
        polyStatsLabel.setText("Object: " + o.name + " | Verts: " + o.verts.size() + " | Faces: " + o.faces.size());

        if (viewport.editMode && viewport.selectType == 0 && viewport.selectedVert >= 0 && viewport.selectedVert < o.verts.size()) {
            Vec3 v = o.verts.get(viewport.selectedVert);
            spX.setValue(v.x); spY.setValue(v.y); spZ.setValue(v.z);
            statusLabel.setText("  Edit Mode (Vertex): Вершина #" + viewport.selectedVert);
        } else if (viewport.editMode && viewport.selectType == 1 && viewport.edgeV1 >= 0 && viewport.edgeV2 >= 0) {
            Vec3 mid = o.verts.get(viewport.edgeV1).add(o.verts.get(viewport.edgeV2)).mul(0.5);
            lastEdgeMid = mid;
            spX.setValue(mid.x); spY.setValue(mid.y); spZ.setValue(mid.z);
            statusLabel.setText("  Edit Mode (Edge): Ребро #" + viewport.edgeV1 + "-" + viewport.edgeV2 + " (двигайте X, Y, Z справа)");
        } else {
            spX.setValue(o.pos.x); spY.setValue(o.pos.y); spZ.setValue(o.pos.z);
            spRotX.setValue(o.rot.x); spRotY.setValue(o.rot.y); spRotZ.setValue(o.rot.z);
            spScaleX.setValue(o.scale.x); spScaleY.setValue(o.scale.y); spScaleZ.setValue(o.scale.z);
            statusLabel.setText(viewport.editMode ? "  Edit Mode: Кликните по вершине, ребру или грани" : "  Object Mode: " + o.name);
        }
        updatingUI = false;
    }

    private void applyUIToSelection() {
        if (updatingUI || viewport.activeObj == null) return;
        MeshObject o = viewport.activeObj;
        double x = ((Number) spX.getValue()).doubleValue();
        double y = ((Number) spY.getValue()).doubleValue();
        double z = ((Number) spZ.getValue()).doubleValue();

        if (viewport.editMode && viewport.selectType == 0 && viewport.selectedVert >= 0) {
            o.verts.set(viewport.selectedVert, new Vec3(x, y, z));
        } else if (viewport.editMode && viewport.selectType == 1 && viewport.edgeV1 >= 0 && viewport.edgeV2 >= 0) {
            Vec3 delta = new Vec3(x, y, z).sub(lastEdgeMid);
            o.verts.set(viewport.edgeV1, o.verts.get(viewport.edgeV1).add(delta));
            o.verts.set(viewport.edgeV2, o.verts.get(viewport.edgeV2).add(delta));
            lastEdgeMid = new Vec3(x, y, z);
        } else {
            o.pos = new Vec3(x, y, z);
            o.rot = new Vec3(((Number) spRotX.getValue()).doubleValue(), ((Number) spRotY.getValue()).doubleValue(), ((Number) spRotZ.getValue()).doubleValue());
            o.scale = new Vec3(((Number) spScaleX.getValue()).doubleValue(), ((Number) spScaleY.getValue()).doubleValue(), ((Number) spScaleZ.getValue()).doubleValue());
        }
        viewport.repaint();
    }

    private void extrudeSelectedFace() {
        if (viewport.activeObj == null || viewport.selectedFace < 0) {
            JOptionPane.showMessageDialog(this, "Переключитесь в Face (Полигоны) и кликните по грани!");
            return;
        }
        String inp = JOptionPane.showInputDialog(this, "Высота выдавливания полигона (мм):", "10");
        if (inp == null) return;
        try {
            viewport.activeObj.extrudeFace(viewport.selectedFace, Double.parseDouble(inp));
            refreshOutliner(); syncUIFromSelection(); viewport.repaint();
        } catch (Exception ignored) {}
    }

    private void insetSelectedFace() {
        if (viewport.activeObj == null || viewport.selectedFace < 0) return;
        viewport.activeObj.scaleFace(viewport.selectedFace, 0.7);
        viewport.repaint();
    }

    private void subdivideMesh() {
        if (viewport.activeObj == null) return;
        viewport.activeObj.subdivide();
        viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void mirrorActiveObject() {
        if (viewport.activeObj == null) return;
        MeshObject mir = viewport.activeObj.createMirrorCopy();
        objects.add(mir); viewport.activeObj = mir;
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void deleteActiveObject() {
        if (viewport.activeObj == null) return;
        objects.remove(viewport.activeObj);
        viewport.activeObj = objects.isEmpty() ? null : objects.get(objects.size() - 1);
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void saveSceneFile(File f) throws Exception {
        List<String> lines = new ArrayList<>();
        for (MeshObject o : objects) {
            lines.add(String.format(Locale.US, "OBJ|%s|%s|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%d",
                o.name, o.type, o.pos.x, o.pos.y, o.pos.z, o.rot.x, o.rot.y, o.rot.z, o.scale.x, o.scale.y, o.scale.z, o.color.getRGB()));
            for (Vec3 v : o.verts) lines.add(String.format(Locale.US, "V|%.4f|%.4f|%.4f", v.x, v.y, v.z));
            for (PolyFace pf : o.faces) {
                StringBuilder sb = new StringBuilder("F");
                for (int idx : pf.v) sb.append("|").append(idx);
                lines.add(sb.toString());
            }
        }
        Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
    }

    private void loadScene() {
        FileDialog fd = new FileDialog(this, "Open Scene (.CMESH)", FileDialog.LOAD);
        fd.setFile("*.cmesh"); fd.setVisible(true);
        if (fd.getFile() == null) return;
        try {
            objects.clear(); MeshObject cur = null;
            for (String line : Files.readAllLines(new File(fd.getDirectory(), fd.getFile()).toPath(), StandardCharsets.UTF_8)) {
                String[] p = line.split("\\|");
                if (p[0].equals("OBJ") && p.length >= 13) {
                    cur = new MeshObject(p[1], p[2]); cur.verts.clear(); cur.faces.clear();
                    cur.pos = new Vec3(Double.parseDouble(p[3]), Double.parseDouble(p[4]), Double.parseDouble(p[5]));
                    cur.rot = new Vec3(Double.parseDouble(p[6]), Double.parseDouble(p[7]), Double.parseDouble(p[8]));
                    cur.scale = new Vec3(Double.parseDouble(p[9]), Double.parseDouble(p[10]), Double.parseDouble(p[11]));
                    cur.color = new Color(Integer.parseInt(p[12]));
                    objects.add(cur);
                } else if (p[0].equals("V") && cur != null && p.length >= 4) {
                    cur.verts.add(new Vec3(Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3])));
                } else if (p[0].equals("F") && cur != null && p.length >= 4) {
                    int[] idx = new int[p.length - 1];
                    for (int i = 1; i < p.length; i++) idx[i - 1] = Integer.parseInt(p[i]);
                    cur.faces.add(new PolyFace(idx));
                }
            }
            viewport.activeObj = objects.isEmpty() ? null : objects.get(0);
            refreshOutliner(); syncUIFromSelection(); viewport.repaint();
        } catch (Exception ex) { JOptionPane.showMessageDialog(this, "Ошибка загрузки: " + ex.getMessage()); }
    }

    private void exportWithChoice() {
        if (objects.isEmpty()) return;
        String[] formats = {
            "OBJ (.obj) — Мировой стандарт для Blender, 3ds Max и игр",
            "STL (.stl) — Мировой стандарт для 3D-печати и слайсеров",
            "PLY (.ply) — Стандарт 3D-сканирования и САПР",
            "CMESH (.cmesh) — Проект CosmoMesh 3D (сохраняет сцену)"
        };
        String choice = (String) JOptionPane.showInputDialog(this, "Выберите формат файла для сохранения:",
            "Сохранить модель как... (Выбор стандарта)", JOptionPane.QUESTION_MESSAGE, null, formats, formats[0]);
        if (choice == null) return;

        String ext = ".obj";
        if (choice.startsWith("STL")) ext = ".stl";
        else if (choice.startsWith("PLY")) ext = ".ply";
        else if (choice.startsWith("CMESH")) ext = ".cmesh";

        FileDialog fd = new FileDialog(this, "Сохранить файл (" + ext.toUpperCase() + ")", FileDialog.SAVE);
        fd.setFile("Model_1" + ext); fd.setVisible(true);
        if (fd.getFile() == null) return;
        File f = new File(fd.getDirectory(), fd.getFile());
        if (!f.getName().toLowerCase().endsWith(ext)) f = new File(f.getParentFile(), f.getName() + ext);

        try {
            if (ext.equals(".obj")) MeshExporter.exportObj(f, objects);
            else if (ext.equals(".stl")) MeshExporter.exportStl(f, objects);
            else if (ext.equals(".ply")) MeshExporter.exportPly(f, objects);
            else if (ext.equals(".cmesh")) saveSceneFile(f);
            JOptionPane.showMessageDialog(this, "Модель сохранена в формате " + ext.toUpperCase() + ":\n" + f.getAbsolutePath());
        } catch (Exception ex) { JOptionPane.showMessageDialog(this, "Ошибка сохранения: " + ex.getMessage()); }
    }
}
