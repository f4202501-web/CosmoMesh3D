import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.*;
import java.util.List;

class BlenderViewport extends JPanel {
    final List<MeshObject> objects;
    MeshObject activeObj = null;

    boolean editMode = false; // false = Object Mode, true = Edit Mode
    int selectType = 0;       // 0 = Vertex, 1 = Edge, 2 = Face
    boolean wireframe = false;

    int selectedVert = -1;
    int edgeV1 = -1, edgeV2 = -1;
    int selectedFace = -1;

    double camYaw = 38, camPitch = 26, camZoom = 4.2;
    private Point lastMouse, pressMouse;
    private final Runnable onSelectionChanged;

    class PolyDraw {
        double depth;
        Path2D path;
        Color fill;
        MeshObject owner;
        int faceIndex;
        PolyDraw(double d, Path2D p, Color c, MeshObject o, int fi) {
            depth = d; path = p; fill = c; owner = o; faceIndex = fi;
        }
    }
    private List<PolyDraw> lastPolys = new ArrayList<>();

    BlenderViewport(List<MeshObject> objects, Runnable onSelectionChanged) {
        this.objects = objects;
        this.onSelectionChanged = onSelectionChanged;

        addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                lastMouse = e.getPoint();
                pressMouse = e.getPoint();
            }
            public void mouseReleased(MouseEvent e) {
                if (pressMouse != null && pressMouse.distance(e.getPoint()) < 4) {
                    handlePick(e.getPoint());
                }
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseDragged(MouseEvent e) {
                if (lastMouse == null) return;
                camYaw += (e.getX() - lastMouse.x) * 0.55;
                camPitch = Math.max(-89.9, Math.min(89.9, camPitch + (e.getY() - lastMouse.y) * 0.55));
                lastMouse = e.getPoint();
                repaint();
            }
        });

        addMouseWheelListener(e -> {
            camZoom = Math.max(0.8, Math.min(18.0, camZoom - e.getWheelRotation() * 0.35));
            repaint();
        });
    }

    private void handlePick(Point pt) {
        if (editMode && activeObj != null && selectType == 0) {
            int bestV = -1;
            double bestDist = 14.0;
            for (int i = 0; i < activeObj.verts.size(); i++) {
                double[] pr = project(activeObj.toWorld(activeObj.verts.get(i)));
                double d = Math.hypot(pr[0] - pt.x, pr[1] - pt.y);
                if (d < bestDist) { bestDist = d; bestV = i; }
            }
            selectedVert = bestV;
            onSelectionChanged.run();
            repaint();
            return;
        }

        if (editMode && activeObj != null && selectType == 1) {
            int bestA = -1, bestB = -1;
            double bestDist = 10.0;
            for (PolyFace f : activeObj.faces) {
                for (int i = 0; i < f.v.length; i++) {
                    int a = f.v[i], b = f.v[(i + 1) % f.v.length];
                    double[] p1 = project(activeObj.toWorld(activeObj.verts.get(a)));
                    double[] p2 = project(activeObj.toWorld(activeObj.verts.get(b)));
                    double d = Line2D.ptSegDist(p1[0], p1[1], p2[0], p2[1], pt.x, pt.y);
                    if (d < bestDist) { bestDist = d; bestA = a; bestB = b; }
                }
            }
            edgeV1 = bestA; edgeV2 = bestB;
            onSelectionChanged.run();
            repaint();
            return;
        }

        for (int i = lastPolys.size() - 1; i >= 0; i--) {
            PolyDraw pd = lastPolys.get(i);
            if (pd.path.contains(pt)) {
                if (editMode && pd.owner == activeObj && selectType == 2) {
                    selectedFace = pd.faceIndex;
                } else {
                    activeObj = pd.owner;
                    selectedVert = -1; edgeV1 = -1; edgeV2 = -1; selectedFace = -1;
                }
                onSelectionChanged.run();
                repaint();
                return;
            }
        }
    }
    private double[] project(Vec3 p) {
        double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
        double x1 = p.x * Math.cos(yaw) - p.z * Math.sin(yaw);
        double z1 = p.x * Math.sin(yaw) + p.z * Math.cos(yaw);
        double y2 = p.y * Math.cos(pitch) - z1 * Math.sin(pitch);
        double z2 = p.y * Math.sin(pitch) + z1 * Math.cos(pitch);
        return new double[]{getWidth() / 2.0 + x1 * camZoom, getHeight() / 2.0 - y2 * camZoom, z2};
    }

    @Override
    protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g.setColor(new Color(56, 56, 56));
        g.fillRect(0, 0, getWidth(), getHeight());

        for (int i = -100; i <= 100; i += 10) {
            if (i == 0) continue;
            g.setColor(i % 50 == 0 ? new Color(82, 82, 82) : new Color(68, 68, 68));
            double[] a1 = project(new Vec3(i, 0, -100)), a2 = project(new Vec3(i, 0, 100));
            g.drawLine((int) a1[0], (int) a1[1], (int) a2[0], (int) a2[1]);
            double[] b1 = project(new Vec3(-100, 0, i)), b2 = project(new Vec3(100, 0, i));
            g.drawLine((int) b1[0], (int) b1[1], (int) b2[0], (int) b2[1]);
        }

        g.setColor(new Color(185, 65, 65));
        double[] x1 = project(new Vec3(-100, 0, 0)), x2 = project(new Vec3(100, 0, 0));
        g.drawLine((int) x1[0], (int) x1[1], (int) x2[0], (int) x2[1]);
        g.setColor(new Color(75, 175, 75));
        double[] y1 = project(new Vec3(0, 0, -100)), y2 = project(new Vec3(0, 0, 100));
        g.drawLine((int) y1[0], (int) y1[1], (int) y2[0], (int) y2[1]);

        List<PolyDraw> polys = new ArrayList<>();
        Vec3 light = new Vec3(0.45, 0.85, 0.4).normalize();

        for (MeshObject o : objects) {
            List<Vec3> wv = new ArrayList<>();
            for (Vec3 v : o.verts) wv.add(o.toWorld(v));

            for (int fi = 0; fi < o.faces.size(); fi++) {
                PolyFace f = o.faces.get(fi);
                if (f.v.length < 3) continue;
                Vec3 v0 = wv.get(f.v[0]), v1 = wv.get(f.v[1]), v2 = wv.get(f.v[2]);
                Vec3 norm = v1.sub(v0).cross(v2.sub(v0)).normalize();

                // Отсечение невидимых задних граней (Backface Culling)
                double[] pn0 = project(v0), pn1 = project(v0.add(norm));
                if (!wireframe && o.color.getAlpha() == 255 && (pn1[2] - pn0[2]) < -0.02) {
                    continue;
                }

                double diff = Math.max(0, norm.dot(light));
                double shade = o.smoothShading
                    ? Math.max(0.35, Math.min(1.0, 0.40 + 0.60 * Math.pow(diff, 0.7)))
                    : Math.max(0.45, Math.min(1.0, 0.55 + 0.45 * diff));

                Color base = o.color;
                if (editMode && o == activeObj && selectType == 2 && fi == selectedFace) {
                    base = new Color(255, 155, 50);
                }

                int alpha = wireframe ? 35 : base.getAlpha();
                Color c = new Color(
                    Math.min(255, (int)(base.getRed() * shade)),
                    Math.min(255, (int)(base.getGreen() * shade)),
                    Math.min(255, (int)(base.getBlue() * shade)),
                    alpha
                );

                Path2D path = new Path2D.Double();
                double maxD = -1e9, avgD = 0;
                for (int i = 0; i < f.v.length; i++) {
                    double[] pr = project(wv.get(f.v[i]));
                    if (i == 0) path.moveTo(pr[0], pr[1]); else path.lineTo(pr[0], pr[1]);
                    avgD += pr[2];
                    if (pr[2] > maxD) maxD = pr[2];
                }
                path.closePath();

                // Комбинированная глубина (70% средняя + 30% ближайшая точка), чтобы накладные детали не проваливались
                double sortDepth = (avgD / f.v.length) * 0.7 + maxD * 0.3;
                polys.add(new PolyDraw(sortDepth, path, c, o, fi));
            }
        }

        polys.sort(Comparator.comparingDouble(p -> p.depth));
        lastPolys = polys;

        for (PolyDraw pd : polys) {
            g.setColor(pd.fill);
            g.fill(pd.path);
            if (pd.owner == activeObj) {
                g.setColor(editMode ? new Color(255, 145, 35) : new Color(235, 130, 30));
            } else {
                g.setColor(new Color(30, 30, 30));
            }
            g.draw(pd.path);
        }

        if (editMode && activeObj != null && selectType == 1 && edgeV1 >= 0 && edgeV2 >= 0) {
            double[] p1 = project(activeObj.toWorld(activeObj.verts.get(edgeV1)));
            double[] p2 = project(activeObj.toWorld(activeObj.verts.get(edgeV2)));
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(3.2f));
            g.drawLine((int) p1[0], (int) p1[1], (int) p2[0], (int) p2[1]);
            g.setStroke(new BasicStroke(1f));
        }

        if (editMode && activeObj != null) {
            for (int i = 0; i < activeObj.verts.size(); i++) {
                double[] pr = project(activeObj.toWorld(activeObj.verts.get(i)));
                boolean isSel = (selectType == 0 && i == selectedVert) || (selectType == 1 && (i == edgeV1 || i == edgeV2));
                g.setColor(isSel ? Color.WHITE : new Color(255, 140, 20));
                int r = isSel ? 5 : 3;
                g.fillRect((int) pr[0] - r, (int) pr[1] - r, r * 2, r * 2);
            }
        }

        double[] cur = project(new Vec3(0, 0, 0));
        int cx = (int) cur[0], cy = (int) cur[1];
        g.setColor(Color.WHITE);
        g.drawOval(cx - 7, cy - 7, 14, 14);
        g.setColor(new Color(220, 60, 60));
        g.drawLine(cx - 10, cy, cx + 10, cy);
        g.drawLine(cx, cy - 10, cx, cy + 10);

        int gx = getWidth() - 55, gy = 55;
        double yaw = Math.toRadians(camYaw), pitch = Math.toRadians(camPitch);
        Vec3[] axes = { new Vec3(26, 0, 0), new Vec3(0, 0, 26), new Vec3(0, 26, 0) };
        Color[] cols = { new Color(225, 70, 70), new Color(85, 195, 75), new Color(75, 140, 235) };
        String[] names = { "X", "Y", "Z" };
        g.setStroke(new BasicStroke(2.2f));
        for (int i = 0; i < 3; i++) {
            double x1a = axes[i].x * Math.cos(yaw) - axes[i].z * Math.sin(yaw);
            double z1a = axes[i].x * Math.sin(yaw) + axes[i].z * Math.cos(yaw);
            double y2a = axes[i].y * Math.cos(pitch) - z1a * Math.sin(pitch);
            int ex = gx + (int) x1a, ey = gy - (int) y2a;
            g.setColor(cols[i]);
            g.drawLine(gx, gy, ex, ey);
            g.setFont(new Font("Tahoma", Font.BOLD, 11));
            g.drawString(names[i], ex + 4, ey + 4);
        }
    }
}
