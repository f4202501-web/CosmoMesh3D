import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

class CosmoPlugins {
    static void saveScene(Component parent, List<MeshObject> objects) {
        FileDialog fd = new FileDialog((Frame) SwingUtilities.getWindowAncestor(parent), "Сохранить сцену (.CMESH)", FileDialog.SAVE);
        fd.setFile("Scene.cmesh");
        fd.setVisible(true);
        if (fd.getFile() == null) return;
        File f = new File(fd.getDirectory(), fd.getFile());
        if (!f.getName().toLowerCase().endsWith(".cmesh")) f = new File(f.getParentFile(), f.getName() + ".cmesh");

        try {
            List<String> lines = new ArrayList<>();
            for (MeshObject o : objects) {
                lines.add(String.format(Locale.US, "OBJ|%s|%s|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%d|%b",
                    o.name, o.type, o.pos.x, o.pos.y, o.pos.z, o.rot.x, o.rot.y, o.rot.z,
                    o.scale.x, o.scale.y, o.scale.z, o.color.getRGB(), o.smoothShading));
                for (Vec3 v : o.verts) lines.add(String.format(Locale.US, "V|%.4f|%.4f|%.4f", v.x, v.y, v.z));
                for (PolyFace pf : o.faces) {
                    StringBuilder sb = new StringBuilder("F");
                    for (int idx : pf.v) sb.append("|").append(idx);
                    lines.add(sb.toString());
                }
            }
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
            JOptionPane.showMessageDialog(parent, "Сцена сохранена:\n" + f.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent, "Ошибка сохранения: " + ex.getMessage());
        }
    }

    static void loadScene(Component parent, List<MeshObject> objects, Runnable onReload) {
        FileDialog fd = new FileDialog((Frame) SwingUtilities.getWindowAncestor(parent), "Открыть сцену (.CMESH)", FileDialog.LOAD);
        fd.setVisible(true);
        if (fd.getFile() == null) return;
        File f = new File(fd.getDirectory(), fd.getFile());

        try {
            List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            objects.clear();
            MeshObject cur = null;
            for (String line : lines) {
                String[] p = line.split("\\|");
                if (p[0].equals("OBJ") && p.length >= 14) {
                    cur = new MeshObject(p[1], p[2]);
                    cur.verts.clear(); cur.faces.clear();
                    cur.pos = new Vec3(Double.parseDouble(p[3]), Double.parseDouble(p[4]), Double.parseDouble(p[5]));
                    cur.rot = new Vec3(Double.parseDouble(p[6]), Double.parseDouble(p[7]), Double.parseDouble(p[8]));
                    cur.scale = new Vec3(Double.parseDouble(p[9]), Double.parseDouble(p[10]), Double.parseDouble(p[11]));
                    cur.color = new Color(Integer.parseInt(p[12]), true);
                    cur.smoothShading = Boolean.parseBoolean(p[13]);
                    objects.add(cur);
                } else if (p[0].equals("V") && cur != null && p.length >= 4) {
                    cur.verts.add(new Vec3(Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3])));
                } else if (p[0].equals("F") && cur != null && p.length >= 4) {
                    int[] idx = new int[p.length - 1];
                    for (int i = 1; i < p.length; i++) idx[i - 1] = Integer.parseInt(p[i]);
                    cur.faces.add(new PolyFace(idx));
                }
            }
            onReload.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent, "Ошибка загрузки: " + ex.getMessage());
        }
    }

    static void openScriptingDialog(JFrame parent, List<MeshObject> objects, Runnable onChanged) {
        JDialog dlg = new JDialog(parent, "Scripting & Plugins — Генератор 3D-сцен", true);
        dlg.setSize(640, 440);
        dlg.setLocationRelativeTo(parent);
        dlg.setLayout(new BorderLayout(8, 8));

        JTextArea area = new JTextArea(
            "# Скрипт генерации (нажмите Run)\n" +
            "clear\n" +
            "add Cube\n" +
            "scale 1.4 1.0 1.1\n" +
            "color 195 145 90\n"
        );
        area.setBackground(new Color(28, 30, 34));
        area.setForeground(new Color(140, 225, 160));
        area.setCaretColor(Color.WHITE);
        area.setFont(new Font("Consolas", Font.PLAIN, 13));

        JPanel presets = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        presets.add(new JLabel("Готовые плагины:"));
        JButton bHouse = new JButton("Дом с крышей");
        bHouse.addActionListener(e -> area.setText(
            "clear\nadd Cube\nscale 1.4 1.0 1.1\ncolor 195 145 90\n" +
            "add Cube\nmove 0 18 0\nscale 1.7 0.65 1.4\ninset 3 0.05\ncolor 165 55 45\n" +
            "add Cube\nmove -4 -4 13.5\nscale 0.35 0.65 0.04\ncolor 85 45 20\n" +
            "add Cube\nmove 7 1 13.5\nscale 0.45 0.45 0.04\ncolor 120 205 245\n"
        ));
        JButton bTower = new JButton("Башня");
        bTower.addActionListener(e -> area.setText("clear\nadd Cylinder\nscale 0.8 1.5 0.8\ncolor 160 165 175\nadd Cone\nmove 0 28 0\ncolor 180 60 50\n"));
        presets.add(bHouse); presets.add(bTower);

        JButton btnRun = new JButton("Выполнить скрипт (Run)");
        btnRun.setBackground(new Color(235, 130, 35));
        btnRun.addActionListener(e -> {
            runScript(area.getText(), objects);
            onChanged.run();
            dlg.dispose();
        });

        dlg.add(presets, BorderLayout.NORTH);
        dlg.add(new JScrollPane(area), BorderLayout.CENTER);
        dlg.add(btnRun, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    static void runScript(String code, List<MeshObject> objects) {
        MeshObject cur = objects.isEmpty() ? null : objects.get(objects.size() - 1);
        for (String raw : code.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split("\\s+");
            try {
                switch (p[0].toLowerCase()) {
                    case "clear": objects.clear(); cur = null; break;
                    case "add": cur = new MeshObject(p[1] + "." + (objects.size() + 1), p[1]); objects.add(cur); break;
                    case "move": if (cur != null) cur.pos = new Vec3(Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3])); break;
                    case "scale": if (cur != null) cur.scale = new Vec3(Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3])); break;
                    case "color": if (cur != null) cur.color = new Color(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])); break;
                    case "inset": if (cur != null) cur.scaleFace(Integer.parseInt(p[1]), Double.parseDouble(p[2])); break;
                }
            } catch (Exception ignored) {}
        }
    }
}
class PepakuraUnfoldDialog extends JDialog {
    private boolean showFlaps = true;
    private boolean showPairNumbers = true;
    private double printScale = 2.2;

    PepakuraUnfoldDialog(JFrame parent, MeshObject obj) {
        super(parent, "Pepakura Designer — Развёртка на плоскость с нумерацией склейки (А4)", true);
        setSize(940, 660);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());

        Map<String, Integer> edgePairIds = new HashMap<>();
        int nextPairId = 1;
        for (PolyFace f : obj.faces) {
            for (int i = 0; i < f.v.length; i++) {
                int a = f.v[i], b = f.v[(i + 1) % f.v.length];
                String key = Math.min(a, b) + "_" + Math.max(a, b);
                if (!edgePairIds.containsKey(key)) edgePairIds.put(key, nextPairId++);
            }
        }

        JPanel sheet = new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                g.setColor(new Color(42, 45, 50));
                g.fillRect(0, 0, getWidth(), getHeight());
                int pw = 800, ph = 540;
                int px = (getWidth() - pw) / 2, py = (getHeight() - ph) / 2;
                g.setColor(Color.WHITE);
                g.fillRect(px, py, pw, ph);
                g.setColor(Color.BLACK);
                g.drawRect(px, py, pw, ph);

                g.setFont(new Font("Tahoma", Font.BOLD, 12));
                g.drawString("РАЗВЁРТКА: " + obj.name + " | Одинаковые синие цифры на рёбрах = места склейки деталей", px + 16, py + 22);

                int cols = Math.max(2, (int) Math.ceil(Math.sqrt(obj.faces.size())));
                int cellW = (pw - 60) / cols;
                int rows = (int) Math.ceil((double) obj.faces.size() / cols);
                int cellH = (ph - 70) / Math.max(1, rows);

                Set<Integer> flapPlaced = new HashSet<>();

                for (int fi = 0; fi < obj.faces.size(); fi++) {
                    PolyFace f = obj.faces.get(fi);
                    if (f.v.length < 3) continue;

                    Vec3 p0 = obj.toWorld(obj.verts.get(f.v[0]));
                    Vec3 p1 = obj.toWorld(obj.verts.get(f.v[1]));
                    Vec3 p2 = obj.toWorld(obj.verts.get(f.v[2]));
                    Vec3 uAxis = p1.sub(p0).normalize();
                    Vec3 normal = uAxis.cross(p2.sub(p0)).normalize();
                    Vec3 vAxis = normal.cross(uAxis).normalize();

                    double[] ux = new double[f.v.length];
                    double[] uy = new double[f.v.length];
                    double minX = 1e9, maxX = -1e9, minY = 1e9, maxY = -1e9;

                    for (int i = 0; i < f.v.length; i++) {
                        Vec3 d = obj.toWorld(obj.verts.get(f.v[i])).sub(p0);
                        ux[i] = d.dot(uAxis) * printScale;
                        uy[i] = d.dot(vAxis) * printScale;
                        minX = Math.min(minX, ux[i]); maxX = Math.max(maxX, ux[i]);
                        minY = Math.min(minY, uy[i]); maxY = Math.max(maxY, uy[i]);
                    }

                    int col = fi % cols, row = fi / cols;
                    double cx = px + 30 + col * cellW + cellW / 2.0 - (minX + maxX) / 2.0;
                    double cy = py + 45 + row * cellH + cellH / 2.0 - (minY + maxY) / 2.0;

                    java.awt.geom.Path2D poly = new java.awt.geom.Path2D.Double();
                    for (int i = 0; i < f.v.length; i++) {
                        double sx = cx + ux[i], sy = cy + uy[i];
                        if (i == 0) poly.moveTo(sx, sy); else poly.lineTo(sx, sy);
                    }
                    poly.closePath();

                    g.setColor(new Color(obj.color.getRed(), obj.color.getGreen(), obj.color.getBlue(), 65));
                    g.fill(poly);

                    for (int i = 0; i < f.v.length; i++) {
                        int n = (i + 1) % f.v.length;
                        int a = f.v[i], b = f.v[n];
                        String key = Math.min(a, b) + "_" + Math.max(a, b);
                        int pairId = edgePairIds.getOrDefault(key, 0);

                        double x1 = cx + ux[i], y1 = cy + uy[i];
                        double x2 = cx + ux[n], y2 = cy + uy[n];
                        double dx = x2 - x1, dy = y2 - y1;
                        double len = Math.hypot(dx, dy);
                        if (len < 8) continue;

                        double nx = dy / len * 9.0, ny = -dx / len * 9.0;

                        if (showFlaps && len >= 14 && !flapPlaced.contains(pairId)) {
                            flapPlaced.add(pairId);
                            g.setColor(new Color(110, 120, 135));
                            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, 0f));
                            java.awt.geom.Path2D flap = new java.awt.geom.Path2D.Double();
                            flap.moveTo(x1, y1);
                            flap.lineTo(x1 + dx * 0.18 + nx, y1 + dy * 0.18 + ny);
                            flap.lineTo(x2 - dx * 0.18 + nx, y2 - dy * 0.18 + ny);
                            flap.lineTo(x2, y2);
                            g.draw(flap);
                        }

                        if (showPairNumbers && pairId > 0) {
                            g.setColor(new Color(20, 85, 195));
                            g.setFont(new Font("Tahoma", Font.BOLD, 9));
                            int tx = (int) ((x1 + x2) / 2.0 - nx * 0.75) - 4;
                            int ty = (int) ((y1 + y2) / 2.0 - ny * 0.75) + 3;
                            g.drawString(String.valueOf(pairId), tx, ty);
                        }
                    }

                    g.setColor(Color.BLACK);
                    g.setStroke(new BasicStroke(1.6f));
                    g.draw(poly);
                    g.setFont(new Font("Tahoma", Font.BOLD, 10));
                    g.drawString("Грань " + (fi + 1), (int) (cx + (minX + maxX) / 2.0 - 16), (int) (cy + (minY + maxY) / 2.0 + 4));
                }
            }
        };

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        bar.setBackground(new Color(36, 36, 36));

        JCheckBox chkFlaps = new JCheckBox("Клапаны склейки", true);
        chkFlaps.setForeground(Color.WHITE);
        chkFlaps.setBackground(new Color(36, 36, 36));
        chkFlaps.addActionListener(e -> { showFlaps = chkFlaps.isSelected(); sheet.repaint(); });

        JCheckBox chkNums = new JCheckBox("Номера парных рёбер", true);
        chkNums.setForeground(Color.WHITE);
        chkNums.setBackground(new Color(36, 36, 36));
        chkNums.addActionListener(e -> { showPairNumbers = chkNums.isSelected(); sheet.repaint(); });

        JSlider slScale = new JSlider(10, 45, 22);
        slScale.addChangeListener(e -> { printScale = slScale.getValue() / 10.0; sheet.repaint(); });

        JButton btnSavePng = new JButton("Сохранить выкройку (.PNG для печати А4)");
        btnSavePng.setBackground(new Color(235, 130, 35));
        btnSavePng.addActionListener(e -> {
            File f = new File(obj.name + "_Razvertka_A4.png");
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(sheet.getWidth(), sheet.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
            sheet.paint(img.getGraphics());
            try {
                javax.imageio.ImageIO.write(img, "png", f);
                JOptionPane.showMessageDialog(this, "Развёртка сохранена в файл:\n" + f.getAbsolutePath());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Ошибка сохранения: " + ex.getMessage());
            }
        });

        bar.add(chkFlaps);
        bar.add(chkNums);
        bar.add(new JLabel("<html><font color='white'>Масштаб:</font></html>"));
        bar.add(slScale);
        bar.add(btnSavePng);

        add(sheet, BorderLayout.CENTER);
        add(bar, BorderLayout.SOUTH);
    }
}
