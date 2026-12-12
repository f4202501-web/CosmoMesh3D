import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

class CosmoPlugins {
    static void saveScene(Frame parent, List<MeshObject> objects) {
        FileDialog fd = new FileDialog(parent, "Save Scene (.cmesh)", FileDialog.SAVE);
        fd.setFile("Scene_1.cmesh");
        fd.setVisible(true);
        if (fd.getFile() == null) return;
        File f = new File(fd.getDirectory(), fd.getFile());
        if (!f.getName().toLowerCase().endsWith(".cmesh")) f = new File(f.getParentFile(), f.getName() + ".cmesh");

        try {
            List<String> lines = new ArrayList<>();
            for (MeshObject o : objects) {
                lines.add(String.format(Locale.US, "OBJ|%s|%s|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%.3f|%d",
                    o.name, o.type, o.pos.x, o.pos.y, o.pos.z, o.rot.x, o.rot.y, o.rot.z,
                    o.scale.x, o.scale.y, o.scale.z, o.color.getRGB()));
                for (Vec3 v : o.verts) {
                    lines.add(String.format(Locale.US, "V|%.4f|%.4f|%.4f", v.x, v.y, v.z));
                }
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

    static void loadScene(Frame parent, List<MeshObject> objects, Runnable onDone) {
        FileDialog fd = new FileDialog(parent, "Open Scene (.cmesh)", FileDialog.LOAD);
        fd.setFile("*.cmesh");
        fd.setVisible(true);
        if (fd.getFile() == null) return;
        File f = new File(fd.getDirectory(), fd.getFile());

        try {
            objects.clear();
            MeshObject cur = null;
            for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                String[] p = line.split("\\|");
                if (p[0].equals("OBJ") && p.length >= 13) {
                    cur = new MeshObject(p[1], p[2]);
                    cur.verts.clear();
                    cur.faces.clear();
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
            onDone.run();
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent, "Ошибка загрузки: " + ex.getMessage());
        }
    }
    static void openScriptingDialog(Frame parent, List<MeshObject> objects, Runnable onSceneUpdated) {
        JDialog dlg = new JDialog(parent, "CosmoMesh Scripting & Plugins", true);
        dlg.setSize(600, 440);
        dlg.setLocationRelativeTo(parent);
        dlg.setLayout(new BorderLayout(8, 8));
        dlg.getContentPane().setBackground(new Color(40, 40, 40));

        JTextArea editor = new JTextArea();
        editor.setBackground(new Color(28, 28, 28));
        editor.setForeground(new Color(140, 225, 145));
        editor.setCaretColor(Color.WHITE);
        editor.setFont(new Font("Consolas", Font.PLAIN, 13));
        editor.setText(
            "# Скрипт построения модели\n" +
            "# Команды: clear, add <Cube|Cylinder|Cone|UV Sphere|Torus>, move <x> <y> <z>, scale <x> <y> <z>, extrude <face> <dist>, inset <face> <k>, subdivide, color <r> <g> <b>\n\n" +
            "clear\nadd Cube\nextrude 3 12\ninset 3 0.1\ncolor 215 120 55\n"
        );

        JPanel presets = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 6));
        presets.setBackground(new Color(48, 48, 48));
        JLabel lbl = new JLabel("Генераторы:");
        lbl.setForeground(Color.WHITE);
        presets.add(lbl);

        JButton pHouse = darkBtn("Дом с крышей");
        pHouse.addActionListener(e -> editor.setText("clear\nadd Cube\nscale 1.4 1.0 1.2\nextrude 3 12\ninset 3 0.05\ncolor 210 155 95\n"));

        JButton pRocket = darkBtn("Космо-ракета");
        pRocket.addActionListener(e -> editor.setText("clear\nadd Cylinder\nscale 0.8 1.4 0.8\ncolor 220 225 235\nadd Cone\nmove 0 32 0\nscale 0.75 0.9 0.75\ncolor 230 70 50\n"));

        JButton pCrystal = darkBtn("Кристалл");
        pCrystal.addActionListener(e -> editor.setText("clear\nadd Cylinder\nscale 0.7 1.3 0.7\nextrude 17 12\ninset 17 0.05\nextrude 16 12\ninset 16 0.05\ncolor 85 185 245\n"));

        presets.add(pHouse); presets.add(pRocket); presets.add(pCrystal);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        bottom.setBackground(new Color(48, 48, 48));
        JButton btnRun = new JButton("Выполнить скрипт (Run)");
        btnRun.setBackground(new Color(235, 130, 35));
        btnRun.setForeground(Color.BLACK);
        btnRun.setFont(new Font("Tahoma", Font.BOLD, 12));
        btnRun.addActionListener(e -> {
            executeScript(editor.getText(), objects);
            onSceneUpdated.run();
            dlg.dispose();
        });
        JButton btnClose = darkBtn("Закрыть");
        btnClose.addActionListener(e -> dlg.dispose());
        bottom.add(btnClose); bottom.add(btnRun);

        dlg.add(presets, BorderLayout.NORTH);
        dlg.add(new JScrollPane(editor), BorderLayout.CENTER);
        dlg.add(bottom, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private static JButton darkBtn(String text) {
        JButton b = new JButton(text);
        b.setBackground(new Color(65, 65, 65));
        b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        return b;
    }

    static void executeScript(String code, List<MeshObject> objects) {
        MeshObject active = objects.isEmpty() ? null : objects.get(objects.size() - 1);
        int idx = objects.size() + 1;
        for (String raw : code.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] t = line.split("\\s+");
            String cmd = t[0].toLowerCase();
            try {
                if (cmd.equals("clear")) { objects.clear(); active = null; }
                else if (cmd.equals("add") && t.length >= 2) {
                    String type = line.substring(4).trim();
                    active = new MeshObject(type + "." + String.format("%03d", idx++), type);
                    objects.add(active);
                } else if (cmd.equals("move") && active != null && t.length >= 4) {
                    active.pos = new Vec3(Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]));
                } else if (cmd.equals("scale") && active != null && t.length >= 4) {
                    active.scale = new Vec3(Double.parseDouble(t[1]), Double.parseDouble(t[2]), Double.parseDouble(t[3]));
                } else if (cmd.equals("extrude") && active != null && t.length >= 3) {
                    active.extrudeFace(Integer.parseInt(t[1]), Double.parseDouble(t[2]));
                } else if (cmd.equals("inset") && active != null && t.length >= 3) {
                    active.scaleFace(Integer.parseInt(t[1]), Double.parseDouble(t[2]));
                } else if (cmd.equals("subdivide") && active != null) {
                    active.subdivide();
                } else if (cmd.equals("color") && active != null && t.length >= 4) {
                    active.color = new Color(Integer.parseInt(t[1]), Integer.parseInt(t[2]), Integer.parseInt(t[3]));
                }
            } catch (Exception ignored) {}
        }
    }
}
