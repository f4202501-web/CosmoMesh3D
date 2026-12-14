import java.awt.Color;
import java.util.*;

class Vec3 {
    double x, y, z;
    Vec3(double x, double y, double z) { this.x = x; this.y = y; this.z = z; }
    Vec3 add(Vec3 b) { return new Vec3(x + b.x, y + b.y, z + b.z); }
    Vec3 sub(Vec3 b) { return new Vec3(x - b.x, y - b.y, z - b.z); }
    Vec3 mul(double s) { return new Vec3(x * s, y * s, z * s); }
    Vec3 cross(Vec3 b) { return new Vec3(y * b.z - z * b.y, z * b.x - x * b.z, x * b.y - y * b.x); }
    double dot(Vec3 b) { return x * b.x + y * b.y + z * b.z; }
    Vec3 normalize() {
        double len = Math.sqrt(x * x + y * y + z * z);
        return len > 1e-6 ? new Vec3(x / len, y / len, z / len) : new Vec3(0, 1, 0);
    }
}

class PolyFace {
    int[] v;
    PolyFace(int... v) { this.v = v; }
}

class MeshObject {
    String name;
    String type;
    Vec3 pos = new Vec3(0, 0, 0);
    Vec3 rot = new Vec3(0, 0, 0);
    Vec3 scale = new Vec3(1, 1, 1);
    Color color = new Color(185, 190, 198);
    boolean smoothShading = false;

    List<Vec3> verts = new ArrayList<>();
    List<PolyFace> faces = new ArrayList<>();

    MeshObject(String name, String type) {
        this.name = name;
        this.type = type;
        buildPrimitive(type);
    }

    void buildPrimitive(String type) {
        verts.clear();
        faces.clear();
        switch (type) {
            case "Plane":
                verts.addAll(Arrays.asList(
                    new Vec3(-14, 0, -14), new Vec3(14, 0, -14),
                    new Vec3(14, 0, 14), new Vec3(-14, 0, 14)
                ));
                faces.add(new PolyFace(0, 3, 2, 1));
                break;

            case "Cube":
                verts.addAll(Arrays.asList(
                    new Vec3(-12, -12, -12), new Vec3(12, -12, -12),
                    new Vec3(12, 12, -12), new Vec3(-12, 12, -12),
                    new Vec3(-12, -12, 12), new Vec3(12, -12, 12),
                    new Vec3(12, 12, 12), new Vec3(-12, 12, 12)
                ));
                faces.add(new PolyFace(0, 3, 2, 1));
                faces.add(new PolyFace(4, 5, 6, 7));
                faces.add(new PolyFace(0, 1, 5, 4));
                faces.add(new PolyFace(2, 3, 7, 6));
                faces.add(new PolyFace(0, 4, 7, 3));
                faces.add(new PolyFace(1, 2, 6, 5));
                break;

            case "Cylinder":
                int segs = 16;
                for (int i = 0; i < segs; i++) {
                    double a = 2 * Math.PI * i / segs;
                    double x = Math.cos(a) * 11, z = Math.sin(a) * 11;
                    verts.add(new Vec3(x, -14, z));
                    verts.add(new Vec3(x, 14, z));
                }
                int[] bot = new int[segs], top = new int[segs];
                for (int i = 0; i < segs; i++) {
                    int n = (i + 1) % segs;
                    faces.add(new PolyFace(i * 2, i * 2 + 1, n * 2 + 1, n * 2));
                    bot[segs - 1 - i] = i * 2;
                    top[i] = i * 2 + 1;
                }
                faces.add(new PolyFace(bot));
                faces.add(new PolyFace(top));
                break;

            case "Cone":
                int cSegs = 16;
                verts.add(new Vec3(0, 16, 0));
                int[] cBot = new int[cSegs];
                for (int i = 0; i < cSegs; i++) {
                    double a = 2 * Math.PI * i / cSegs;
                    verts.add(new Vec3(Math.cos(a) * 12, -12, Math.sin(a) * 12));
                    cBot[cSegs - 1 - i] = i + 1;
                }
                for (int i = 0; i < cSegs; i++) {
                    faces.add(new PolyFace(0, (i + 1) % cSegs + 1, i + 1));
                }
                faces.add(new PolyFace(cBot));
                break;

            case "UV Sphere":
                int rings = 10, sectors = 16;
                for (int r = 0; r <= rings; r++) {
                    double v = Math.PI * r / rings;
                    double y = Math.cos(v) * 14, rad = Math.sin(v) * 14;
                    for (int s = 0; s < sectors; s++) {
                        double u = 2 * Math.PI * s / sectors;
                        verts.add(new Vec3(Math.cos(u) * rad, y, Math.sin(u) * rad));
                    }
                }
                for (int r = 0; r < rings; r++) {
                    for (int s = 0; s < sectors; s++) {
                        int ns = (s + 1) % sectors;
                        faces.add(new PolyFace(r * sectors + s, r * sectors + ns, (r + 1) * sectors + ns, (r + 1) * sectors + s));
                    }
                }
                break;

            case "Torus":
                int mainSeg = 18, tubeSeg = 10;
                double R = 13, rTube = 4.5;
                for (int i = 0; i < mainSeg; i++) {
                    double theta = 2 * Math.PI * i / mainSeg;
                    for (int j = 0; j < tubeSeg; j++) {
                        double phi = 2 * Math.PI * j / tubeSeg;
                        double x = (R + rTube * Math.cos(phi)) * Math.cos(theta);
                        double y = rTube * Math.sin(phi);
                        double z = (R + rTube * Math.cos(phi)) * Math.sin(theta);
                        verts.add(new Vec3(x, y, z));
                    }
                }
                for (int i = 0; i < mainSeg; i++) {
                    int ni = (i + 1) % mainSeg;
                    for (int j = 0; j < tubeSeg; j++) {
                        int nj = (j + 1) % tubeSeg;
                        faces.add(new PolyFace(i * tubeSeg + j, ni * tubeSeg + j, ni * tubeSeg + nj, i * tubeSeg + nj));
                    }
                }
                break;
        }
    }
    void extrudeFace(int faceIdx, double dist) {
        if (faceIdx < 0 || faceIdx >= faces.size()) return;
        PolyFace f = faces.get(faceIdx);
        int n = f.v.length;
        if (n < 3) return;

        Vec3 v0 = verts.get(f.v[0]), v1 = verts.get(f.v[1]), v2 = verts.get(f.v[2]);
        Vec3 normal = v1.sub(v0).cross(v2.sub(v0)).normalize();

        int[] newIdx = new int[n];
        for (int i = 0; i < n; i++) {
            Vec3 oldV = verts.get(f.v[i]);
            newIdx[i] = verts.size();
            verts.add(oldV.add(normal.mul(dist)));
        }

        for (int i = 0; i < n; i++) {
            int next = (i + 1) % n;
            faces.add(new PolyFace(f.v[i], f.v[next], newIdx[next], newIdx[i]));
        }
        f.v = newIdx;
    }

    void scaleFace(int faceIdx, double factor) {
        if (faceIdx < 0 || faceIdx >= faces.size()) return;
        PolyFace f = faces.get(faceIdx);
        Vec3 center = new Vec3(0, 0, 0);
        for (int idx : f.v) center = center.add(verts.get(idx));
        center = center.mul(1.0 / f.v.length);

        for (int idx : f.v) {
            Vec3 p = verts.get(idx);
            verts.set(idx, center.add(p.sub(center).mul(factor)));
        }
    }

    void subdivide() {
        List<PolyFace> nextFaces = new ArrayList<>();
        Map<String, Integer> midCache = new HashMap<>();

        for (PolyFace f : faces) {
            if (f.v.length == 4) {
                int a = f.v[0], b = f.v[1], c = f.v[2], d = f.v[3];
                int mAB = getOrMakeMid(a, b, midCache);
                int mBC = getOrMakeMid(b, c, midCache);
                int mCD = getOrMakeMid(c, d, midCache);
                int mDA = getOrMakeMid(d, a, midCache);
                int centerIdx = verts.size();
                Vec3 center = verts.get(a).add(verts.get(b)).add(verts.get(c)).add(verts.get(d)).mul(0.25);
                verts.add(center);

                nextFaces.add(new PolyFace(a, mAB, centerIdx, mDA));
                nextFaces.add(new PolyFace(mAB, b, mBC, centerIdx));
                nextFaces.add(new PolyFace(centerIdx, mBC, c, mCD));
                nextFaces.add(new PolyFace(mDA, centerIdx, mCD, d));
            } else {
                nextFaces.add(f);
            }
        }
        faces.clear();
        faces.addAll(nextFaces);
    }

    void bisectHalf(boolean horizontal) {
        List<PolyFace> nextFaces = new ArrayList<>();
        Map<String, Integer> midCache = new HashMap<>();

        for (PolyFace f : faces) {
            if (f.v.length == 4) {
                int a = f.v[0], b = f.v[1], c = f.v[2], d = f.v[3];
                double dyAB = Math.abs(verts.get(a).y - verts.get(b).y);
                double dyBC = Math.abs(verts.get(b).y - verts.get(c).y);
                boolean splitAB = horizontal ? (dyAB > dyBC) : (dyAB <= dyBC);

                if (splitAB) {
                    int mAB = getOrMakeMid(a, b, midCache);
                    int mCD = getOrMakeMid(c, d, midCache);
                    nextFaces.add(new PolyFace(a, mAB, mCD, d));
                    nextFaces.add(new PolyFace(mAB, b, c, mCD));
                } else {
                    int mBC = getOrMakeMid(b, c, midCache);
                    int mDA = getOrMakeMid(d, a, midCache);
                    nextFaces.add(new PolyFace(a, b, mBC, mDA));
                    nextFaces.add(new PolyFace(mDA, mBC, c, d));
                }
            } else {
                nextFaces.add(f);
            }
        }
        faces.clear();
        faces.addAll(nextFaces);
    }

    private int getOrMakeMid(int i1, int i2, Map<String, Integer> cache) {
        String key = Math.min(i1, i2) + "_" + Math.max(i1, i2);
        if (cache.containsKey(key)) return cache.get(key);
        int idx = verts.size();
        verts.add(verts.get(i1).add(verts.get(i2)).mul(0.5));
        cache.put(key, idx);
        return idx;
    }
    Vec3 toWorld(Vec3 v) {
        double px = v.x * scale.x, py = v.y * scale.y, pz = v.z * scale.z;
        double rx = Math.toRadians(rot.x), ry = Math.toRadians(rot.y), rz = Math.toRadians(rot.z);

        double y1 = py * Math.cos(rx) - pz * Math.sin(rx);
        double z1 = py * Math.sin(rx) + pz * Math.cos(rx);
        py = y1; pz = z1;

        double x2 = px * Math.cos(ry) + pz * Math.sin(ry);
        double z2 = -px * Math.sin(ry) + pz * Math.cos(ry);
        px = x2; pz = z2;

        double x3 = px * Math.cos(rz) - py * Math.sin(rz);
        double y3 = px * Math.sin(rz) + py * Math.cos(rz);
        return new Vec3(x3 + pos.x, y3 + pos.y, pz + pos.z);
    }

    MeshObject createMirrorCopy() {
        MeshObject m = new MeshObject(this.name + "_Mirror", this.type);
        m.pos = new Vec3(-this.pos.x + 28, this.pos.y, this.pos.z);
        m.rot = new Vec3(this.rot.x, -this.rot.y, this.rot.z);
        m.scale = new Vec3(this.scale.x, this.scale.y, this.scale.z);
        m.color = this.color;
        m.verts.clear();
        for (Vec3 v : this.verts) m.verts.add(new Vec3(-v.x, v.y, v.z));
        m.faces.clear();
        for (PolyFace f : this.faces) {
            int[] rev = new int[f.v.length];
            for (int i = 0; i < f.v.length; i++) rev[i] = f.v[f.v.length - 1 - i];
            m.faces.add(new PolyFace(rev));
        }
        return m;
    }
}

class MeshExporter {
    static void exportObj(java.io.File f, List<MeshObject> objects) throws Exception {
        StringBuilder sb = new StringBuilder("# CosmoMesh 3D OBJ Export\n");
        int vOffset = 1;
        for (MeshObject o : objects) {
            sb.append("o ").append(o.name).append("\n");
            for (Vec3 v : o.verts) {
                Vec3 w = o.toWorld(v);
                sb.append(String.format(Locale.US, "v %.4f %.4f %.4f\n", w.x, w.y, w.z));
            }
            for (PolyFace pf : o.faces) {
                sb.append("f");
                for (int idx : pf.v) sb.append(" ").append(idx + vOffset);
                sb.append("\n");
            }
            vOffset += o.verts.size();
        }
        java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static void exportStl(java.io.File f, List<MeshObject> objects) throws Exception {
        StringBuilder sb = new StringBuilder("solid CosmoMesh3D\n");
        for (MeshObject o : objects) {
            List<Vec3> wv = new ArrayList<>();
            for (Vec3 v : o.verts) wv.add(o.toWorld(v));
            for (PolyFace pf : o.faces) {
                for (int i = 1; i < pf.v.length - 1; i++) {
                    Vec3 a = wv.get(pf.v[0]), b = wv.get(pf.v[i]), c = wv.get(pf.v[i + 1]);
                    Vec3 n = b.sub(a).cross(c.sub(a)).normalize();
                    sb.append(String.format(Locale.US, "  facet normal %.4f %.4f %.4f\n    outer loop\n", n.x, n.y, n.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n", a.x, a.y, a.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n", b.x, b.y, b.z));
                    sb.append(String.format(Locale.US, "      vertex %.4f %.4f %.4f\n    endloop\n  endfacet\n", c.x, c.y, c.z));
                }
            }
        }
        sb.append("endsolid CosmoMesh3D\n");
        java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static void exportPly(java.io.File f, List<MeshObject> objects) throws Exception {
        List<Vec3> allV = new ArrayList<>();
        List<int[]> allF = new ArrayList<>();
        for (MeshObject o : objects) {
            int off = allV.size();
            for (Vec3 v : o.verts) allV.add(o.toWorld(v));
            for (PolyFace pf : o.faces) {
                int[] shifted = new int[pf.v.length];
                for (int i = 0; i < pf.v.length; i++) shifted[i] = pf.v[i] + off;
                allF.add(shifted);
            }
        }
        StringBuilder sb = new StringBuilder("ply\nformat ascii 1.0\n");
        sb.append("element vertex ").append(allV.size()).append("\nproperty float x\nproperty float y\nproperty float z\n");
        sb.append("element face ").append(allF.size()).append("\nproperty list uchar int vertex_indices\nend_header\n");
        for (Vec3 v : allV) sb.append(String.format(Locale.US, "%.4f %.4f %.4f\n", v.x, v.y, v.z));
        for (int[] pf : allF) {
            sb.append(pf.length);
            for (int idx : pf) sb.append(" ").append(idx);
            sb.append("\n");
        }
        java.nio.file.Files.write(f.toPath(), sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
}
