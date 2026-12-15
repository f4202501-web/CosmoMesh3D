import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;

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
        JButton bTower = new JButton("Башня с крыльями");
        bTower.addActionListener(e -> area.setText(
            "clear\nadd Cube\nscale 1.2 1.8 1.2\ncolor 185 195 210\n" +
            "add Cone\nmove 0 34 0\nscale 1.3 1.1 1.3\ncolor 210 75 65\n" +
            "add Cube\nmove -18 -5 0\nscale 0.6 1.2 0.8\ncolor 155 165 180\n" +
            "add Cube\nmove 18 -5 0\nscale 0.6 1.2 0.8\ncolor 155 165 180\n"
        ));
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
    private double printScale = 1.6;

    static class FlatPoly {
        double[] x, y;
        int[] pairIds;
        boolean[] isFold;
        Color color;
        int labelNum;
    }

    PepakuraUnfoldDialog(JFrame parent, List<MeshObject> allObjects) {
        super(parent, "Pepakura Designer — Связная развёртка всей модели на плоскость (А4)", true);
        setSize(980, 680);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());

        List<FlatPoly> unfolded = buildConnectedUnfold(allObjects);

        JPanel sheet = new JPanel() {
            @Override
            protected void paintComponent(Graphics g0) {
                super.paintComponent(g0);
                Graphics2D g = (Graphics2D) g0;
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                g.setColor(new Color(42, 45, 50));
                g.fillRect(0, 0, getWidth(), getHeight());
                int pw = 860, ph = 560;
                int px = (getWidth() - pw) / 2, py = (getHeight() - ph) / 2;
                g.setColor(Color.WHITE);
                g.fillRect(px, py, pw, ph);
                g.setColor(Color.BLACK);
                g.drawRect(px, py, pw, ph);

                g.setFont(new Font("Tahoma", Font.BOLD, 12));
                g.drawString("СВЯЗНАЯ РАЗВЁРТКА МОДЕЛИ (" + allObjects.size() + " дет.) | Сплошная — рез, Пунктир — сгиб, Синие цифры — склейка", px + 14, py + 22);

                double minX = 1e9, maxX = -1e9, minY = 1e9, maxY = -1e9;
                for (FlatPoly fp : unfolded) {
                    for (int i = 0; i < fp.x.length; i++) {
                        minX = Math.min(minX, fp.x[i]); maxX = Math.max(maxX, fp.x[i]);
                        minY = Math.min(minY, fp.y[i]); maxY = Math.max(maxY, fp.y[i]);
                    }
                }
                if (minX >= maxX) return;

                double fit = Math.min((pw - 70.0) / (maxX - minX), (ph - 80.0) / (maxY - minY)) * (printScale / 1.6);
                double ox = px + pw / 2.0 - ((minX + maxX) / 2.0) * fit;
                double oy = py + ph / 2.0 + 12 - ((minY + maxY) / 2.0) * fit;

                Set<Integer> flapPlaced = new HashSet<>();

                for (FlatPoly fp : unfolded) {
                    int n = fp.x.length;
                    Path2D path = new Path2D.Double();
                    double cx = 0, cy = 0;
                    for (int i = 0; i < n; i++) {
                        double sx = ox + fp.x[i] * fit, sy = oy + fp.y[i] * fit;
                        if (i == 0) path.moveTo(sx, sy); else path.lineTo(sx, sy);
                        cx += sx; cy += sy;
                    }
                    path.closePath();
                    cx /= n; cy /= n;

                    g.setColor(new Color(fp.color.getRed(), fp.color.getGreen(), fp.color.getBlue(), 60));
                    g.fill(path);

                    for (int i = 0; i < n; i++) {
                        int next = (i + 1) % n;
                        double x1 = ox + fp.x[i] * fit, y1 = oy + fp.y[i] * fit;
                        double x2 = ox + fp.x[next] * fit, y2 = oy + fp.y[next] * fit;
                        double dx = x2 - x1, dy = y2 - y1;
                        double len = Math.hypot(dx, dy);
                        if (len < 3) continue;

                        if (fp.isFold[i]) {
                            g.setColor(new Color(140, 145, 155));
                            g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
                            g.drawLine((int) x1, (int) y1, (int) x2, (int) y2);
                        } else {
                            g.setColor(Color.BLACK);
                            g.setStroke(new BasicStroke(1.6f));
                            g.drawLine((int) x1, (int) y1, (int) x2, (int) y2);

                            double nx = dy / len, ny = -dx / len;
                            if ((cx - (x1 + x2) / 2.0) * nx + (cy - (y1 + y2) / 2.0) * ny > 0) {
                                nx = -nx; ny = -ny;
                            }

                            int pid = fp.pairIds[i];
                            if (showFlaps && pid > 0 && len >= 14 && !flapPlaced.contains(pid)) {
                                flapPlaced.add(pid);
                                g.setColor(new Color(110, 120, 135));
                                g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{3f, 3f}, 0f));
                                Path2D flap = new Path2D.Double();
                                flap.moveTo(x1, y1);
                                flap.lineTo(x1 + dx * 0.18 + nx * 8.0, y1 + dy * 0.18 + ny * 8.0);
                                flap.lineTo(x2 - dx * 0.18 + nx * 8.0, y2 - dy * 0.18 + ny * 8.0);
                                flap.lineTo(x2, y2);
                                g.draw(flap);
                            }

                            if (showPairNumbers && pid > 0 && len >= 12) {
                                g.setColor(new Color(15, 80, 195));
                                g.setFont(new Font("Tahoma", Font.BOLD, 9));
                                int tx = (int) ((x1 + x2) / 2.0 - nx * 9.0) - 4;
                                int ty = (int) ((y1 + y2) / 2.0 - ny * 9.0) + 3;
                                g.drawString(String.valueOf(pid), tx, ty);
                            }
                        }
                    }

                    g.setColor(new Color(60, 60, 60));
                    g.setFont(new Font("Tahoma", Font.PLAIN, 9));
                    g.drawString("#" + fp.labelNum, (int) cx - 6, (int) cy + 3);
                }
                g.setStroke(new BasicStroke(1f));
            }
        };

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        bar.setBackground(new Color(36, 36, 36));

        JCheckBox chkFlaps = new JCheckBox("Клапаны склейки", true);
        chkFlaps.setForeground(Color.WHITE); chkFlaps.setBackground(new Color(36, 36, 36));
        chkFlaps.addActionListener(e -> { showFlaps = chkFlaps.isSelected(); sheet.repaint(); });

        JCheckBox chkNums = new JCheckBox("Номера пар склейки", true);
        chkNums.setForeground(Color.WHITE); chkNums.setBackground(new Color(36, 36, 36));
        chkNums.addActionListener(e -> { showPairNumbers = chkNums.isSelected(); sheet.repaint(); });

        JSlider slScale = new JSlider(8, 28, 16);
        slScale.addChangeListener(e -> { printScale = slScale.getValue() / 10.0; sheet.repaint(); });

        JButton btnSavePng = new JButton("Сохранить выкройку (.PNG для печати А4)");
        btnSavePng.setBackground(new Color(235, 130, 35));
        btnSavePng.addActionListener(e -> {
            File f = new File("Razvertka_Modeli_A4.png");
            BufferedImage img = new BufferedImage(sheet.getWidth(), sheet.getHeight(), BufferedImage.TYPE_INT_RGB);
            sheet.paint(img.getGraphics());
            try {
                ImageIO.write(img, "png", f);
                JOptionPane.showMessageDialog(this, "Связная развёртка сохранена:\n" + f.getAbsolutePath());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Ошибка: " + ex.getMessage());
            }
        });

        bar.add(chkFlaps); bar.add(chkNums);
        bar.add(new JLabel("<html><font color='white'>Масштаб:</font></html>"));
        bar.add(slScale); bar.add(btnSavePng);

        add(sheet, BorderLayout.CENTER);
        add(bar, BorderLayout.SOUTH);
    }
    private List<FlatPoly> buildConnectedUnfold(List<MeshObject> objs) {
        List<FlatPoly> result = new ArrayList<>();
        double cursorX = 0, cursorY = 0, rowMaxH = 0;
        int globalFaceNum = 1, nextPair = 1;

        for (MeshObject obj : objs) {
            int fCount = obj.faces.size();
            if (fCount == 0) continue;

            Map<String, Integer> edgePair = new HashMap<>();
            Map<String, List<int[]>> edgeAdj = new HashMap<>();
            for (int fi = 0; fi < fCount; fi++) {
                PolyFace f = obj.faces.get(fi);
                for (int ei = 0; ei < f.v.length; ei++) {
                    int a = f.v[ei], b = f.v[(ei + 1) % f.v.length];
                    String key = Math.min(a, b) + "_" + Math.max(a, b);
                    edgePair.putIfAbsent(key, nextPair++);
                    edgeAdj.computeIfAbsent(key, k -> new ArrayList<>()).add(new int[]{fi, ei});
                }
            }

            boolean[] visited = new boolean[fCount];
            Map<Integer, FlatPoly> placed = new HashMap<>();
            Queue<Integer> q = new LinkedList<>();

            visited[0] = true;
            q.add(0);
            placed.put(0, projectFace2D(obj, 0, -1, 0, 0, 1, 0, globalFaceNum++, edgePair));

            while (!q.isEmpty()) {
                int curFi = q.poll();
                FlatPoly curFp = placed.get(curFi);
                PolyFace curFace = obj.faces.get(curFi);

                for (int ei = 0; ei < curFace.v.length; ei++) {
                    int a = curFace.v[ei], b = curFace.v[(ei + 1) % curFace.v.length];
                    String key = Math.min(a, b) + "_" + Math.max(a, b);
                    List<int[]> adj = edgeAdj.get(key);
                    if (adj == null || adj.size() < 2) continue;

                    for (int[] nb : adj) {
                        int nbFi = nb[0], nbEi = nb[1];
                        if (nbFi == curFi || visited[nbFi]) continue;

                        double ax = curFp.x[ei], ay = curFp.y[ei];
                        double bx = curFp.x[(ei + 1) % curFace.v.length], by = curFp.y[(ei + 1) % curFace.v.length];
                        FlatPoly cand = projectFace2D(obj, nbFi, nbEi, bx, by, ax, ay, globalFaceNum++, edgePair);

                        if (!overlapsAny(cand, placed.values())) {
                            visited[nbFi] = true;
                            curFp.isFold[ei] = true;
                            cand.isFold[nbEi] = true;
                            placed.put(nbFi, cand);
                            q.add(nbFi);
                        }
                    }
                }
            }

            for (int fi = 0; fi < fCount; fi++) {
                if (!visited[fi]) {
                    FlatPoly fp = projectFace2D(obj, fi, -1, 0, 0, 1, 0, globalFaceNum++, edgePair);
                    double maxRight = -1e9;
                    for (FlatPoly p : placed.values()) for (double vx : p.x) maxRight = Math.max(maxRight, vx);
                    for (int i = 0; i < fp.x.length; i++) fp.x[i] += maxRight + 12;
                    placed.put(fi, fp);
                }
            }

            double bMinX = 1e9, bMaxX = -1e9, bMinY = 1e9, bMaxY = -1e9;
            for (FlatPoly p : placed.values()) {
                for (int i = 0; i < p.x.length; i++) {
                    bMinX = Math.min(bMinX, p.x[i]); bMaxX = Math.max(bMaxX, p.x[i]);
                    bMinY = Math.min(bMinY, p.y[i]); bMaxY = Math.max(bMaxY, p.y[i]);
                }
            }
            if (cursorX > 0 && cursorX + (bMaxX - bMinX) > 360) {
                cursorX = 0;
                cursorY += rowMaxH + 25;
                rowMaxH = 0;
            }
            for (FlatPoly p : placed.values()) {
                for (int i = 0; i < p.x.length; i++) {
                    p.x[i] += cursorX - bMinX;
                    p.y[i] += cursorY - bMinY;
                }
                result.add(p);
            }
            cursorX += (bMaxX - bMinX) + 28;
            rowMaxH = Math.max(rowMaxH, bMaxY - bMinY);
        }
        return result;
    }

    private FlatPoly projectFace2D(MeshObject obj, int fi, int anchorEdge, double tx0, double ty0, double tx1, double ty1, int labelNum, Map<String, Integer> edgePair) {
        PolyFace f = obj.faces.get(fi);
        int n = f.v.length;
        Vec3 p0 = obj.toWorld(obj.verts.get(f.v[0]));
        Vec3 p1 = obj.toWorld(obj.verts.get(f.v[1]));
        Vec3 p2 = obj.toWorld(obj.verts.get(f.v[2]));
        Vec3 u = p1.sub(p0).normalize();
        Vec3 norm = u.cross(p2.sub(p0)).normalize();
        Vec3 v = norm.cross(u).normalize();

        double[] lx = new double[n], ly = new double[n];
        for (int i = 0; i < n; i++) {
            Vec3 d = obj.toWorld(obj.verts.get(f.v[i])).sub(p0);
            lx[i] = d.dot(u);
            ly[i] = d.dot(v);
        }

        FlatPoly fp = new FlatPoly();
        fp.x = new double[n]; fp.y = new double[n];
        fp.pairIds = new int[n]; fp.isFold = new boolean[n];
        fp.color = obj.color; fp.labelNum = labelNum;

        for (int i = 0; i < n; i++) {
            int a = f.v[i], b = f.v[(i + 1) % n];
            fp.pairIds[i] = edgePair.getOrDefault(Math.min(a, b) + "_" + Math.max(a, b), 0);
        }

        if (anchorEdge < 0) {
            fp.x = lx; fp.y = ly;
            return fp;
        }

        int e0 = anchorEdge, e1 = (anchorEdge + 1) % n;
        double sx0 = lx[e0], sy0 = ly[e0], sx1 = lx[e1], sy1 = ly[e1];
        double angS = Math.atan2(sy1 - sy0, sx1 - sx0);
        double angT = Math.atan2(ty1 - ty0, tx1 - tx0);
        double rot = angT - angS;
        double cos = Math.cos(rot), sin = Math.sin(rot);

        for (int i = 0; i < n; i++) {
            double dx = lx[i] - sx0, dy = ly[i] - sy0;
            fp.x[i] = tx0 + dx * cos - dy * sin;
            fp.y[i] = ty0 + dx * sin + dy * cos;
        }
        return fp;
    }

    private boolean overlapsAny(FlatPoly cand, Collection<FlatPoly> others) {
        double cx = 0, cy = 0;
        for (int i = 0; i < cand.x.length; i++) { cx += cand.x[i]; cy += cand.y[i]; }
        cx /= cand.x.length; cy /= cand.y.length;
        for (FlatPoly o : others) {
            double ox = 0, oy = 0;
            for (int i = 0; i < o.x.length; i++) { ox += o.x[i]; oy += o.y[i]; }
            ox /= o.x.length; oy /= o.y.length;
            if (Math.hypot(cx - ox, cy - oy) < 6.0) return true;
        }
        return false;
    }
}
