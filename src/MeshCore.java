import java.awt.Color;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
    String name, type;
    Vec3 pos = new Vec3(0, 0, 0), rot = new Vec3(0, 0, 0), scale = new Vec3(1, 1, 1);
    Color color = new Color(185, 190, 200);
    boolean smoothShading = false;
    List<Vec3> verts = new ArrayList<>();
    List<PolyFace> faces = new ArrayList<>();

    MeshObject(String name, String type) {
        this.name = name; this.type = type;
        buildPrimitive();
    }

    void buildPrimitive() {
        verts.clear(); faces.clear();
        if ("Plane".equals(type)) {
            verts.addAll(Arrays.asList(new Vec3(-15,0,-15), new Vec3(15,0,-15), new Vec3(15,0,15), new Vec3(-15,0,15)));
            faces.add(new PolyFace(0, 3, 2, 1));
        } else if ("Cube".equals(type)) {
            verts.addAll(Arrays.asList(
                new Vec3(-12,-12,-12), new Vec3(12,-12,-12), new Vec3(12,12,-12), new Vec3(-12,12,-12),
                new Vec3(-12,-12, 12), new Vec3(12,-12, 12), new Vec3(12,12, 12), new Vec3(-12,12, 12)
            ));
            faces.add(new PolyFace(0,3,2,1)); faces.add(new PolyFace(4,5,6,7)); faces.add(new PolyFace(0,1,5,4));
            faces.add(new PolyFace(2,3,7,6)); faces.add(new PolyFace(0,4,7,3)); faces.add(new PolyFace(1,2,6,5));
        } else if ("Cylinder".equals(type)) {
            int segs = 16;
            for (int i = 0; i < segs; i++) {
                double a = 2 * Math.PI * i / segs;
                verts.add(new Vec3(Math.cos(a) * 12, -14, Math.sin(a) * 12));
                verts.add(new Vec3(Math.cos(a) * 12, 14, Math.sin(a) * 12));
            }
            int[] bot = new int[segs], top = new int[segs];
            for (int i = 0; i < segs; i++) {
                int n = (i + 1) % segs;
                faces.add(new PolyFace(i * 2, i * 2 + 1, n * 2 + 1, n * 2));
                bot[segs - 1 - i] = i * 2; top[i] = i * 2 + 1;
            }
            faces.add(new PolyFace(bot)); faces.add(new PolyFace(top));
        } else if ("Cone".equals(type)) {
            int segs = 16;
            verts.add(new Vec3(0, 16, 0));
            int[] bot = new int[segs];
            for (int i = 0; i < segs; i++) {
                double a = 2 * Math.PI * i / segs;
                verts.add(new Vec3(Math.cos(a) * 14, -14, Math.sin(a) * 14));
                bot[segs - 1 - i] = i + 1;
            }
            for (int i = 0; i < segs; i++) faces.add(new PolyFace(0, (i + 1) % segs + 1, i + 1));
            faces.add(new PolyFace(bot));
        } else if ("UV Sphere".equals(type)) {
            int rings = 10, sectors = 16;
            for (int r = 0; r <= rings; r++) {
                double v = Math.PI * r / rings, y = Math.cos(v) * 15, rad = Math.sin(v) * 15;
                for (int s = 0; s < sectors; s++) {
                    double u = 2 * Math.PI * s / sectors;
                    verts.add(new Vec3(Math.cos(u) * rad, y, Math.sin(u) * rad));
                }
            }
            for (int r = 0; r < rings; r++)
                for (int s = 0; s < sectors; s++) {
                    int ns = (s + 1) % sectors;
                    faces.add(new PolyFace(r * sectors + s, r * sectors + ns, (r + 1) * sectors + ns, (r + 1) * sectors + s));
                }
        } else if ("Torus".equals(type)) {
            int mainSegs = 18, tubeSegs = 10;
            double R = 14, r = 5;
            for (int i = 0; i < mainSegs; i++) {
                double u = 2 * Math.PI * i / mainSegs;
                for (int j = 0; j < tubeSegs; j++) {
                    double v = 2 * Math.PI * j / tubeSegs;
                    verts.add(new Vec3((R + r * Math.cos(v)) * Math.cos(u), r * Math.sin(v), (R + r * Math.cos(v)) * Math.sin(u)));
                }
            }
            for (int i = 0; i < mainSegs; i++) {
                int ni = (i + 1) % mainSegs;
                for (int j = 0; j < tubeSegs; j++) {
                    int nj = (j + 1) % tubeSegs;
                    faces.add(new PolyFace(i * tubeSegs + j, ni * tubeSegs + j, ni * tubeSegs + nj, i * tubeSegs + nj));
                }
            }
        }
    }
    int extrudeFace(int faceIdx, double dist) {
        if (faceIdx < 0 || faceIdx >= faces.size()) return -1;
        PolyFace oldFace = faces.get(faceIdx);
        int n = oldFace.v.length;
        if (n < 3) return -1;

        Vec3 v0 = verts.get(oldFace.v[0]), v1 = verts.get(oldFace.v[1]), v2 = verts.get(oldFace.v[2]);
        Vec3 norm = v1.sub(v0).cross(v2.sub(v0)).normalize();

        int[] newIdx = new int[n];
        for (int i = 0; i < n; i++) {
            newIdx[i] = verts.size();
            verts.add(verts.get(oldFace.v[i]).add(norm.mul(dist)));
        }
        for (int i = 0; i < n; i++) {
            int next = (i + 1) % n;
            faces.add(new PolyFace(oldFace.v[i], oldFace.v[next], newIdx[next], newIdx[i]));
        }
        faces.set(faceIdx, new PolyFace(newIdx));
        return faceIdx;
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
        Map<String, Integer> edgeMid = new HashMap<>();
        for (PolyFace f : faces) {
            int n = f.v.length;
            Vec3 center = new Vec3(0, 0, 0);
            for (int idx : f.v) center = center.add(verts.get(idx));
            int cIdx = verts.size();
            verts.add(center.mul(1.0 / n));

            int[] mids = new int[n];
            for (int i = 0; i < n; i++) {
                int a = f.v[i], b = f.v[(i + 1) % n];
                String key = Math.min(a, b) + "_" + Math.max(a, b);
                if (!edgeMid.containsKey(key)) {
                    edgeMid.put(key, verts.size());
                    verts.add(verts.get(a).add(verts.get(b)).mul(0.5));
                }
                mids[i] = edgeMid.get(key);
            }
            for (int i = 0; i < n; i++) {
                int prevMid = mids[(i + n - 1) % n];
                nextFaces.add(new PolyFace(prevMid, f.v[i], mids[i], cIdx));
            }
        }
        faces = nextFaces;
    }

    MeshObject createMirrorCopy() {
        MeshObject copy = new MeshObject(name + "_Mirror", type);
        copy.verts.clear();
        copy.faces.clear();
        for (Vec3 v : verts) copy.verts.add(new Vec3(-v.x, v.y, v.z));
        for (PolyFace f : faces) {
            int[] rev = new int[f.v.length];
            for (int i = 0; i < f.v.length; i++) rev[i] = f.v[f.v.length - 1 - i];
            copy.faces.add(new PolyFace(rev));
        }
        copy.pos = new Vec3(-pos.x, pos.y, pos.z);
        copy.rot = new Vec3(rot.x, -rot.y, -rot.z);
        copy.scale = new Vec3(scale.x, scale.y, scale.z);
        copy.color = color;
        return copy;
    }

    Vec3 toWorld(Vec3 v) {
        double px = v.x * scale.x, py = v.y * scale.y, pz = v.z * scale.z;
        double rx = Math.toRadians(rot.x), ry = Math.toRadians(rot.y), rz = Math.toRadians(rot.z);
        double y1 = py * Math.cos(rx) - pz * Math.sin(rx), z1 = py * Math.sin(rx) + pz * Math.cos(rx);
        py = y1; pz = z1;
        double x2 = px * Math.cos(ry) + pz * Math.sin(ry), z2 = -px * Math.sin(ry) + pz * Math.cos(ry);
        px = x2; pz = z2;
        double x3 = px * Math.cos(rz) - py * Math.sin(rz), y3 = px * Math.sin(rz) + py * Math.cos(rz);
        return new Vec3(x3 + pos.x, y3 + pos.y, pz + pos.z);
    }
}

class MeshExporter {
    static void exportObj(File f, List<MeshObject> objects) throws Exception {
        StringBuilder sb = new StringBuilder("# CosmoMesh 3D OBJ Export\n");
        int vOffset = 1;
        for (MeshObject o : objects) {
            sb.append("o ").append(o.name.replace(' ', '_')).append("\n");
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
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    static void exportStl(File f, List<MeshObject> objects) throws Exception {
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
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    static void exportPly(File f, List<MeshObject> objects) throws Exception {
        List<Vec3> allVerts = new ArrayList<>();
        List<int[]> allFaces = new ArrayList<>();
        int vOffset = 0;
        for (MeshObject o : objects) {
            for (Vec3 v : o.verts) allVerts.add(o.toWorld(v));
            for (PolyFace pf : o.faces) {
                int[] fIdx = new int[pf.v.length];
                for (int i = 0; i < pf.v.length; i++) fIdx[i] = pf.v[i] + vOffset;
                allFaces.add(fIdx);
            }
            vOffset += o.verts.size();
        }
        StringBuilder sb = new StringBuilder();
        sb.append("ply\nformat ascii 1.0\ncomment Exported from CosmoMesh 3D\n");
        sb.append("element vertex ").append(allVerts.size()).append("\n");
        sb.append("property float x\nproperty float y\nproperty float z\n");
        sb.append("element face ").append(allFaces.size()).append("\n");
        sb.append("property list uchar int vertex_indices\nend_header\n");
        for (Vec3 v : allVerts) sb.append(String.format(Locale.US, "%.4f %.4f %.4f\n", v.x, v.y, v.z));
        for (int[] face : allFaces) {
            sb.append(face.length);
            for (int idx : face) sb.append(" ").append(idx);
            sb.append("\n");
        }
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }
}
