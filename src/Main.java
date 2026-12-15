import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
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
    private JToggleButton btnWire;
    private JPanel editToolsPanel;

    private JSpinner spX, spY, spZ, spRotX, spRotY, spRotZ, spScaleX, spScaleY, spScaleZ;
    private boolean updatingUI = false;
    private int objCounter = 1;

    private final Color BL_DARK = new Color(36, 36, 36);
    private final Color BL_PANEL = new Color(48, 48, 48);
    private final Color BL_BORDER = new Color(28, 28, 28);
    private final Color BL_ORANGE = new Color(235, 130, 35);
    private final Color BL_TEXT = new Color(225, 225, 225);

    CosmoMeshFrame() {
        setTitle("CosmoMesh 3D v2.4 — Моделирование и Развёртка (Pepakura) [Scene.cmesh]");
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
        setupBlenderHotkeys();
    }

    private void setupBlenderHotkeys() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (e.getID() != KeyEvent.KEY_PRESSED) return false;
            Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
            boolean typingInField = (focus instanceof JTextField && !(focus.getParent() instanceof JSpinner.DefaultEditor));
            if (typingInField) return false;

            int code = e.getKeyCode();
            if (code == KeyEvent.VK_TAB) {
                if (focus != null) viewport.requestFocusInWindow();
                cbMode.setSelectedIndex(viewport.editMode ? 0 : 1);
                return true;
            }
            if (e.isControlDown() && code == KeyEvent.VK_S) {
                exportFile(true);
                return true;
            }
            if (code == KeyEvent.VK_P && viewport.activeObj != null) {
                new PepakuraUnfoldDialog(this, viewport.activeObj).setVisible(true);
                return true;
            }
            if (code == KeyEvent.VK_Z) {
                viewport.wireframe = !viewport.wireframe;
                btnWire.setSelected(viewport.wireframe);
                viewport.repaint();
                return true;
            }
            if (code == KeyEvent.VK_X || code == KeyEvent.VK_DELETE) {
                deleteActiveObject();
                return true;
            }
            if (viewport.editMode) {
                if (code == KeyEvent.VK_1) { cbSelectType.setSelectedIndex(0); return true; }
                if (code == KeyEvent.VK_2) { cbSelectType.setSelectedIndex(1); return true; }
                if (code == KeyEvent.VK_3) { cbSelectType.setSelectedIndex(2); return true; }
                if (code == KeyEvent.VK_E) { extrudeSelectedFace(); return true; }
                if (code == KeyEvent.VK_I) { insetSelectedFace(); return true; }
                if (code == KeyEvent.VK_K) { knifeCutMesh(); return true; }
            }
            if (code == KeyEvent.VK_NUMPAD1 || code == KeyEvent.VK_F1) { viewport.camYaw = 0; viewport.camPitch = 0; viewport.repaint(); return true; }
            if (code == KeyEvent.VK_NUMPAD3 || code == KeyEvent.VK_F2) { viewport.camYaw = 90; viewport.camPitch = 0; viewport.repaint(); return true; }
            if (code == KeyEvent.VK_NUMPAD7 || code == KeyEvent.VK_F3) { viewport.camYaw = 0; viewport.camPitch = 89.9; viewport.repaint(); return true; }
            if (code == KeyEvent.VK_NUMPAD0 || code == KeyEvent.VK_F4) { viewport.camYaw = 38; viewport.camPitch = 26; viewport.repaint(); return true; }
            return false;
        });
    }
    private Image createBlenderLogo() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(BL_ORANGE);
        g.fillRoundRect(4, 4, 56, 56, 16, 16);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(4f));
        g.drawOval(16, 16, 32, 32);
        g.setColor(new Color(45, 115, 210));
        g.fillOval(24, 24, 16, 16);
        g.dispose();
        return img;
    }

    private JPanel buildTopHeader() {
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(BL_DARK);
        top.setBorder(new MatteBorder(0, 0, 1, 0, BL_BORDER));

        JMenuBar mb = new JMenuBar();
        mb.setBackground(BL_DARK);
        mb.setBorder(null);

        JMenu mFile = darkMenu("File (Файл)");
        mFile.add(darkItem("New Scene (Новая сцена)", () -> { objects.clear(); objCounter = 1; refreshOutliner(); viewport.activeObj = null; viewport.repaint(); }));
        mFile.add(darkItem("Open Scene (.CMESH)...", () -> CosmoPlugins.loadScene(this, objects, () -> {
            viewport.activeObj = objects.isEmpty() ? null : objects.get(0);
            refreshOutliner(); syncUIFromSelection(); viewport.repaint();
        })));
        mFile.add(darkItem("Развёртка на плоскость А4 (Pepakura) [P]...", () -> {
            if (viewport.activeObj != null) new PepakuraUnfoldDialog(this, viewport.activeObj).setVisible(true);
        }));
        mFile.add(darkItem("Save / Export [Ctrl+S]...", () -> exportFile(true)));
        mFile.addSeparator();
        mFile.add(darkItem("Quit (Выход)", () -> System.exit(0)));

        JMenu mAdd = darkMenu("Add (Добавить Mesh)");
        for (String p : new String[]{"Plane", "Cube", "UV Sphere", "Cylinder", "Cone", "Torus"}) {
            mAdd.add(darkItem("Mesh -> " + p, () -> addPrimitive(p)));
        }
        mAdd.addSeparator();
        mAdd.add(darkItem("Конструктор своей фигуры (Многогранник / Звезда)...", this::createCustomPolygonMesh));

        JMenu mMesh = darkMenu("Mesh & Modifiers");
        mMesh.add(darkItem("Extrude Face [E] (Выдавить)", this::extrudeSelectedFace));
        mMesh.add(darkItem("Inset Face [I] (Сузить)", this::insetSelectedFace));
        mMesh.add(darkItem("Knife / Bisect [K] (Разрезать фигуру)", this::knifeCutMesh));
        mMesh.add(darkItem("Subdivide (Разбить полигоны)", this::subdivideMesh));
        mMesh.add(darkItem("Mirror Modifier (Зеркало)", this::mirrorActiveObject));
        mMesh.addSeparator();
        mMesh.add(darkItem("Delete Object [X / Del]", this::deleteActiveObject));

        JMenu mScript = darkMenu("Scripting (Плагины)");
        mScript.add(darkItem("Open Script Console & Plugins...", () -> CosmoPlugins.openScriptingDialog(this, objects, () -> {
            viewport.activeObj = objects.isEmpty() ? null : objects.get(objects.size() - 1);
            refreshOutliner(); syncUIFromSelection(); viewport.repaint();
        })));

        mb.add(mFile); mb.add(mAdd); mb.add(mMesh); mb.add(mScript);

        JPanel modeBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        modeBar.setBackground(BL_PANEL);

        cbMode = new JComboBox<>(new String[]{"Object Mode [Tab]", "Edit Mode [Tab]"});
        cbMode.setBackground(BL_DARK);
        cbMode.setForeground(BL_ORANGE);
        cbMode.setFont(new Font("Tahoma", Font.BOLD, 12));
        cbMode.addActionListener(e -> {
            viewport.editMode = (cbMode.getSelectedIndex() == 1);
            viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
            editToolsPanel.setVisible(viewport.editMode);
            syncUIFromSelection();
            viewport.repaint();
        });

        cbSelectType = new JComboBox<>(new String[]{"Vertex [1]", "Edge [2]", "Face [3]"});
        cbSelectType.setBackground(BL_DARK);
        cbSelectType.setForeground(BL_TEXT);
        cbSelectType.addActionListener(e -> {
            viewport.selectType = cbSelectType.getSelectedIndex();
            viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
            syncUIFromSelection();
            viewport.repaint();
        });

        btnWire = new JToggleButton("Wireframe [Z]");
        btnWire.setBackground(BL_DARK);
        btnWire.setForeground(BL_TEXT);
        btnWire.addActionListener(e -> { viewport.wireframe = btnWire.isSelected(); viewport.repaint(); });

        editToolsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        editToolsPanel.setBackground(BL_PANEL);
        editToolsPanel.setVisible(false);
        editToolsPanel.add(new JLabel("<html><font color='#cccccc'>Выделение:</font></html>"));
        editToolsPanel.add(cbSelectType);
        editToolsPanel.add(blenderBtn("Extrude [E]", true, this::extrudeSelectedFace));
        editToolsPanel.add(blenderBtn("Inset [I]", false, this::insetSelectedFace));
        editToolsPanel.add(blenderBtn("Knife [K]", false, this::knifeCutMesh));
        editToolsPanel.add(blenderBtn("Subdivide", false, this::subdivideMesh));

        modeBar.add(cbMode);
        modeBar.add(editToolsPanel);
        modeBar.add(new JSeparator(SwingConstants.VERTICAL));
        modeBar.add(btnWire);
        modeBar.add(blenderBtn("Развёртка [P]", true, () -> {
            if (viewport.activeObj != null) new PepakuraUnfoldDialog(this, viewport.activeObj).setVisible(true);
        }));
        modeBar.add(blenderBtn("Save / Export...", false, () -> exportFile(true)));

        top.add(mb, BorderLayout.NORTH);
        top.add(modeBar, BorderLayout.SOUTH);
        return top;
    }
    private JPanel buildLeftToolbar() {
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBackground(BL_DARK);
        left.setPreferredSize(new Dimension(118, 0));
        left.setBorder(new MatteBorder(0, 0, 0, 1, BL_BORDER));

        left.add(sectionLbl("  Add Mesh"));
        for (String p : new String[]{"Cube", "Plane", "UV Sphere", "Cylinder", "Cone", "Torus"}) {
            JButton b = blenderBtn("+ " + p, false, () -> addPrimitive(p));
            b.setMaximumSize(new Dimension(110, 24));
            b.setAlignmentX(Component.CENTER_ALIGNMENT);
            left.add(b);
            left.add(Box.createVerticalStrut(3));
        }

        JButton btnCustomPoly = blenderBtn("+ Своя фигура", true, this::createCustomPolygonMesh);
        btnCustomPoly.setMaximumSize(new Dimension(110, 25));
        btnCustomPoly.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(btnCustomPoly);

        left.add(Box.createVerticalStrut(6));
        left.add(sectionLbl("  Tools & Unfold"));
        JButton btnMir = blenderBtn("Mirror (Зеркало)", false, this::mirrorActiveObject);
        btnMir.setMaximumSize(new Dimension(110, 24));
        btnMir.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(btnMir);
        left.add(Box.createVerticalStrut(3));

        JButton btnKnifeLeft = blenderBtn("Разрез (Knife)", false, this::knifeCutMesh);
        btnKnifeLeft.setMaximumSize(new Dimension(110, 24));
        btnKnifeLeft.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(btnKnifeLeft);
        left.add(Box.createVerticalStrut(3));

        JButton btnUnfold = blenderBtn("Развёртка (А4)", true, () -> {
            if (viewport.activeObj != null) new PepakuraUnfoldDialog(this, viewport.activeObj).setVisible(true);
        });
        btnUnfold.setMaximumSize(new Dimension(110, 25));
        btnUnfold.setAlignmentX(Component.CENTER_ALIGNMENT);
        left.add(btnUnfold);

        left.add(Box.createVerticalStrut(6));
        left.add(sectionLbl("  Camera View"));
        left.add(navBtn("Front [F1]", 0, 0));
        left.add(navBtn("Right [F2]", 90, 0));
        left.add(navBtn("Top [F3]", 0, 89.9));
        left.add(navBtn("Iso [F4]", 38, 26));
        return left;
    }

    private JButton navBtn(String text, double yaw, double pitch) {
        JButton b = blenderBtn(text, false, () -> { viewport.camYaw = yaw; viewport.camPitch = pitch; viewport.repaint(); });
        b.setMaximumSize(new Dimension(110, 22));
        b.setAlignmentX(Component.CENTER_ALIGNMENT);
        return b;
    }

    private JPanel buildRightSidebar() {
        JPanel right = new JPanel(new BorderLayout());
        right.setPreferredSize(new Dimension(285, 0));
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
                syncUIFromSelection();
                viewport.repaint();
            }
        });
        outPanel.add(new JScrollPane(outlinerList), BorderLayout.CENTER);
        JPanel props = new JPanel();
        props.setLayout(new BoxLayout(props, BoxLayout.Y_AXIS));
        props.setBackground(BL_PANEL);
        props.setBorder(new EmptyBorder(6, 10, 6, 10));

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

        props.add(Box.createVerticalStrut(6));
        props.add(sectionLbl("Material Presets (Материалы)"));
        JPanel matGrid = new JPanel(new GridLayout(1, 4, 4, 0));
        matGrid.setBackground(BL_PANEL);
        matGrid.setMaximumSize(new Dimension(260, 26));
        matGrid.setAlignmentX(Component.LEFT_ALIGNMENT);
        matGrid.add(blenderBtn("Сталь", false, () -> applyMaterial("Сталь", new Color(185, 195, 210, 255), true)));
        matGrid.add(blenderBtn("Золото", false, () -> applyMaterial("Золото", new Color(245, 195, 65, 255), true)));
        matGrid.add(blenderBtn("Дерево", false, () -> applyMaterial("Дерево", new Color(165, 110, 60, 255), false)));
        matGrid.add(blenderBtn("Стекло", false, () -> applyMaterial("Стекло", new Color(140, 215, 245, 115), true)));
        props.add(matGrid);

        props.add(Box.createVerticalStrut(4));
        JButton btnMatColor = blenderBtn("Custom Color (Свой цвет)", false, () -> {
            if (viewport.activeObj == null && !objects.isEmpty()) viewport.activeObj = objects.get(0);
            if (viewport.activeObj == null) return;
            Color c = JColorChooser.showDialog(this, "Base Color", viewport.activeObj.color);
            if (c != null) { viewport.activeObj.color = c; viewport.repaint(); }
        });
        btnMatColor.setMaximumSize(new Dimension(260, 25));
        btnMatColor.setAlignmentX(Component.LEFT_ALIGNMENT);
        props.add(btnMatColor);

        right.add(outPanel, BorderLayout.NORTH);
        right.add(new JScrollPane(props), BorderLayout.CENTER);
        return right;
    }

    private JPanel buildStatusBar() {
        JPanel sb = new JPanel(new BorderLayout());
        sb.setBackground(BL_DARK);
        sb.setBorder(new MatteBorder(1, 0, 0, 0, BL_BORDER));
        statusLabel = new JLabel("  Бинды: Tab — Edit Mode | E — Extrude | I — Inset | K — Разрез | P — Развёртка (Pepakura А4) | Z — Сетка | Ctrl+S — Сохранить");
        statusLabel.setForeground(new Color(180, 180, 180));
        statusLabel.setFont(new Font("Tahoma", Font.PLAIN, 11));
        statusLabel.setPreferredSize(new Dimension(0, 22));
        sb.add(statusLabel, BorderLayout.WEST);
        return sb;
    }
    private JMenu darkMenu(String title) { JMenu m = new JMenu(title); m.setForeground(BL_TEXT); return m; }
    private JMenuItem darkItem(String title, Runnable r) { JMenuItem mi = new JMenuItem(title); mi.addActionListener(e -> r.run()); return mi; }

    private JLabel sectionLbl(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(new Color(165, 175, 190));
        l.setFont(new Font("Tahoma", Font.BOLD, 11));
        l.setBorder(new EmptyBorder(3, 0, 3, 0));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JButton blenderBtn(String text, boolean accent, Runnable act) {
        JButton b = new JButton(text);
        b.setBackground(accent ? BL_ORANGE : new Color(64, 64, 64));
        b.setForeground(accent ? Color.BLACK : BL_TEXT);
        b.setFont(new Font("Tahoma", accent ? Font.BOLD : Font.PLAIN, 11));
        b.setFocusPainted(false);
        b.setBorder(new LineBorder(BL_BORDER));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> act.run());
        return b;
    }

    private JSpinner propRow(JPanel p, String label, double min, double max, double val, double step) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setBackground(BL_PANEL);
        row.setMaximumSize(new Dimension(260, 23));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(label);
        l.setForeground(BL_TEXT);
        l.setFont(new Font("Tahoma", Font.PLAIN, 11));
        l.setPreferredSize(new Dimension(75, 21));
        JSpinner sp = new JSpinner(new SpinnerNumberModel(val, min, max, step));
        sp.addChangeListener(e -> applyUIToSelection());
        row.add(l, BorderLayout.WEST);
        row.add(sp, BorderLayout.CENTER);
        p.add(row);
        p.add(Box.createVerticalStrut(2));
        return sp;
    }

    private double roundVal(double v) {
        if (Math.abs(v) < 0.001) return 0.0;
        return Math.round(v * 10.0) / 10.0;
    }

    private void applyMaterial(String matName, Color c, boolean metallicOrSmooth) {
        if (viewport.activeObj == null && !objects.isEmpty()) viewport.activeObj = objects.get(0);
        if (viewport.activeObj == null) return;
        viewport.activeObj.color = c;
        viewport.activeObj.smoothShading = metallicOrSmooth;
        statusLabel.setText("  Назначен материал «" + matName + "» для объекта " + viewport.activeObj.name);
        viewport.repaint();
    }

    private void addPrimitive(String type) {
        MeshObject obj = new MeshObject(type + "." + String.format("%03d", objCounter++), type);
        objects.add(obj);
        viewport.activeObj = obj;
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
            spX.setValue(roundVal(v.x)); spY.setValue(roundVal(v.y)); spZ.setValue(roundVal(v.z));
            statusLabel.setText("  Edit Mode: Вершина #" + viewport.selectedVert + " | [Tab] — выход | [P] — Развёртка (А4)");
        } else if (viewport.editMode && viewport.selectType == 1 && viewport.edgeV1 >= 0 && viewport.edgeV2 >= 0) {
            Vec3 mid = o.verts.get(viewport.edgeV1).add(o.verts.get(viewport.edgeV2)).mul(0.5);
            spX.setValue(roundVal(mid.x)); spY.setValue(roundVal(mid.y)); spZ.setValue(roundVal(mid.z));
            statusLabel.setText("  Edit Mode: Ребро (" + viewport.edgeV1 + " - " + viewport.edgeV2 + ")");
        } else {
            spX.setValue(roundVal(o.pos.x)); spY.setValue(roundVal(o.pos.y)); spZ.setValue(roundVal(o.pos.z));
            spRotX.setValue(roundVal(o.rot.x)); spRotY.setValue(roundVal(o.rot.y)); spRotZ.setValue(roundVal(o.rot.z));
            spScaleX.setValue(roundVal(o.scale.x)); spScaleY.setValue(roundVal(o.scale.y)); spScaleZ.setValue(roundVal(o.scale.z));
            if (viewport.editMode && viewport.selectType == 2) {
                statusLabel.setText(viewport.selectedFace >= 0
                    ? "  Edit Mode: Полигон #" + viewport.selectedFace + " — нажмите [E] (Extrude), [I] (Inset) или [K] (Knife)!"
                    : "  Edit Mode [Face Select]: Кликните по грани модели");
            } else {
                statusLabel.setText("  Object Mode: " + o.name + " | [Tab] — Edit Mode | [P] — Развёртка (Pepakura А4)");
            }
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
            Vec3 oldMid = o.verts.get(viewport.edgeV1).add(o.verts.get(viewport.edgeV2)).mul(0.5);
            Vec3 delta = new Vec3(x, y, z).sub(oldMid);
            o.verts.set(viewport.edgeV1, o.verts.get(viewport.edgeV1).add(delta));
            o.verts.set(viewport.edgeV2, o.verts.get(viewport.edgeV2).add(delta));
        } else {
            o.pos = new Vec3(x, y, z);
            o.rot = new Vec3(((Number) spRotX.getValue()).doubleValue(), ((Number) spRotY.getValue()).doubleValue(), ((Number) spRotZ.getValue()).doubleValue());
            o.scale = new Vec3(((Number) spScaleX.getValue()).doubleValue(), ((Number) spScaleY.getValue()).doubleValue(), ((Number) spScaleZ.getValue()).doubleValue());
        }
        viewport.repaint();
    }

    private void createCustomPolygonMesh() {
        JSpinner spSides = new JSpinner(new SpinnerNumberModel(5, 3, 16, 1));
        JSpinner spTopScale = new JSpinner(new SpinnerNumberModel(0.6, 0.0, 2.0, 0.1));
        JSpinner spHeight = new JSpinner(new SpinnerNumberModel(24, 6, 80, 2));
        JCheckBox chkStar = new JCheckBox("Форма звезды (чередование лучей)", false);

        JPanel p = new JPanel(new GridLayout(4, 2, 6, 6));
        p.add(new JLabel("Количество граней (3..16):")); p.add(spSides);
        p.add(new JLabel("Сужение верха (0 = пирамида):")); p.add(spTopScale);
        p.add(new JLabel("Высота фигуры (мм):")); p.add(spHeight);
        p.add(new JLabel("Режим контура:")); p.add(chkStar);

        if (JOptionPane.showConfirmDialog(this, p, "Конструктор своей 3D-фигуры", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        int sides = ((Number) spSides.getValue()).intValue();
        double topSc = ((Number) spTopScale.getValue()).doubleValue();
        double h = ((Number) spHeight.getValue()).doubleValue();
        boolean star = chkStar.isSelected();

        MeshObject obj = new MeshObject("CustomPoly." + String.format("%03d", objCounter++), "Custom");
        obj.verts.clear();
        obj.faces.clear();

        int pts = star ? sides * 2 : sides;
        for (int i = 0; i < pts; i++) {
            double a = 2 * Math.PI * i / pts;
            double r = (star && i % 2 == 1) ? 6.5 : 13.0;
            obj.verts.add(new Vec3(Math.cos(a) * r, -h / 2.0, Math.sin(a) * r));
            obj.verts.add(new Vec3(Math.cos(a) * r * topSc, h / 2.0, Math.sin(a) * r * topSc));
        }

        int[] bot = new int[pts], top = new int[pts];
        for (int i = 0; i < pts; i++) {
            int n = (i + 1) % pts;
            obj.faces.add(new PolyFace(i * 2, i * 2 + 1, n * 2 + 1, n * 2));
            bot[pts - 1 - i] = i * 2;
            top[i] = i * 2 + 1;
        }
        obj.faces.add(new PolyFace(bot));
        if (topSc > 0.05) obj.faces.add(new PolyFace(top));

        objects.add(obj);
        viewport.activeObj = obj;
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void mirrorActiveObject() {
        if (viewport.activeObj == null) return;
        MeshObject mirror = viewport.activeObj.createMirrorCopy();
        objects.add(mirror); viewport.activeObj = mirror;
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void extrudeSelectedFace() {
        if (viewport.activeObj == null || viewport.selectedFace < 0) {
            JOptionPane.showMessageDialog(this, "Сначала переключитесь в Face Select [3] и кликните по грани!");
            return;
        }
        String inp = JOptionPane.showInputDialog(this, "Высота выдавливания полигона (Extrude, мм):", "10");
        if (inp == null) return;
        try {
            double dist = Double.parseDouble(inp);
            viewport.activeObj.extrudeFace(viewport.selectedFace, dist);
            refreshOutliner(); syncUIFromSelection(); viewport.repaint();
        } catch (Exception ignored) {}
    }

    private void insetSelectedFace() {
        if (viewport.activeObj == null || viewport.selectedFace < 0) {
            JOptionPane.showMessageDialog(this, "Сначала выберите полигон [3] кликом по модели!");
            return;
        }
        viewport.activeObj.scaleFace(viewport.selectedFace, 0.7);
        viewport.repaint();
    }

    private void knifeCutMesh() {
        if (viewport.activeObj == null) return;
        String[] opts = {"Вертикальный разрез (по оси X)", "Горизонтальный разрез (по оси Y)"};
        int res = JOptionPane.showOptionDialog(this, "Выберите плоскость разрезания фигуры (Knife / Loop Cut):",
            "Разрез сетки (Knife)", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opts, opts[0]);
        if (res < 0) return;
        viewport.activeObj.bisectHalf(res == 1);
        viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void subdivideMesh() {
        if (viewport.activeObj == null) return;
        viewport.activeObj.subdivide();
        viewport.selectedVert = -1; viewport.edgeV1 = -1; viewport.edgeV2 = -1; viewport.selectedFace = -1;
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void deleteActiveObject() {
        if (viewport.activeObj == null) return;
        objects.remove(viewport.activeObj);
        viewport.activeObj = objects.isEmpty() ? null : objects.get(objects.size() - 1);
        refreshOutliner(); syncUIFromSelection(); viewport.repaint();
    }

    private void exportFile(boolean asObj) {
        if (objects.isEmpty()) return;
        String[] formats = {
            "OBJ (.obj) — Мировой стандарт для Blender, 3ds Max и игр",
            "STL (.stl) — Мировой стандарт для 3D-печати и слайсеров",
            "PLY (.ply) — Стандарт 3D-сканирования и облаков точек",
            "CMESH (.cmesh) — Проект CosmoMesh 3D (сохраняет сцену)"
        };
        String choice = (String) JOptionPane.showInputDialog(
            this, "Выберите формат файла для сохранения модели:", "Сохранить модель как...",
            JOptionPane.QUESTION_MESSAGE, null, formats, asObj ? formats[0] : formats[1]
        );
        if (choice == null) return;

        String ext = ".obj";
        if (choice.startsWith("STL")) ext = ".stl";
        else if (choice.startsWith("PLY")) ext = ".ply";
        else if (choice.startsWith("CMESH")) ext = ".cmesh";

        if (ext.equals(".cmesh")) { CosmoPlugins.saveScene(this, objects); return; }

        FileDialog fd = new FileDialog(this, "Сохранить 3D-модель (" + ext.toUpperCase() + ")", FileDialog.SAVE);
        fd.setFile("Model_1" + ext); fd.setVisible(true);
        if (fd.getFile() == null) return;
        File f = new File(fd.getDirectory(), fd.getFile());
        if (!f.getName().toLowerCase().endsWith(ext)) f = new File(f.getParentFile(), f.getName() + ext);

        try {
            if (ext.equals(".obj")) MeshExporter.exportObj(f, objects);
            else if (ext.equals(".stl")) MeshExporter.exportStl(f, objects);
            else if (ext.equals(".ply")) MeshExporter.exportPly(f, objects);
            JOptionPane.showMessageDialog(this, "Модель сохранена в формате " + ext.toUpperCase() + ":\n" + f.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Ошибка экспорта: " + ex.getMessage());
        }
    }
}
