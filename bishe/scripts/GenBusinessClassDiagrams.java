import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IDependency;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.model.IRealization;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 在 bishe.asta 的「业务类关系图」包中生成 5 张业务处理类关系图（仿论文业务类关系类图）。
 * 仅包含 Controller / Service 接口 / ServiceImpl / Mapper / 工具类 / Agent 类，不包含实体与 DTO。
 * 类名、接口、实现关系与调用/依赖关系均按项目实际源码整理。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenBusinessClassDiagrams.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenBusinessClassDiagrams ../bishe.asta
 */
public class GenBusinessClassDiagrams {

    static final String PKG_NAME = "业务类关系图";
    static final double BOX_W = 210.0;
    static final double BOX_H = 56.0;
    static final String EDGE_COLOR = "#3A3A3A";
    static final String BORDER_COLOR = "#333333";
    static final String TEXT_COLOR = "#1F1F1F";

    static class Node {
        String name;
        String kind; // C controller, S service interface, I impl, M mapper, U util, A agent, AT agent tool, AS agent service
        boolean isInterface;
        String stereotype;
        double x, y;
        IClass cls;
        INodePresentation pres;

        Node(String name, String kind, double x, double y) {
            this.name = name;
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.isInterface = "S".equals(kind) || "M".equals(kind);
            if ("C".equals(kind)) this.stereotype = "Controller";
            else if ("I".equals(kind)) this.stereotype = "ServiceImpl";
            else if ("U".equals(kind)) this.stereotype = "Tool";
            else if ("A".equals(kind)) this.stereotype = "Agent";
            else if ("AT".equals(kind)) this.stereotype = "AgentTool";
            else if ("AS".equals(kind)) this.stereotype = "AgentService";
            else this.stereotype = null;
        }
    }

    static class Edge {
        String type; // D dependency, R realization
        String client;
        String supplier;

        Edge(String type, String client, String supplier) {
            this.type = type;
            this.client = client;
            this.supplier = supplier;
        }
    }

    static class Diag {
        String name;
        Map<String, Node> nodes = new LinkedHashMap<String, Node>();
        List<Edge> edges = new ArrayList<Edge>();

        Diag(String name) { this.name = name; }

        void node(String n, String kind, double x, double y) {
            if (nodes.containsKey(n)) throw new IllegalArgumentException("duplicate node " + n);
            nodes.put(n, new Node(n, kind, x, y));
        }

        void dep(String client, String supplier) {
            edges.add(new Edge("D", client, supplier));
        }

        void real(String impl, String iface) {
            edges.add(new Edge("R", impl, iface));
        }
    }

    static List<Diag> diags = new ArrayList<Diag>();

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0] : "../bishe.asta";
        try {
            buildDiags();
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            ClassDiagramEditor de = pa.getDiagramEditorFactory().getClassDiagramEditor();

            for (INamedElement el : new ArrayList<INamedElement>(Arrays.asList(project.getOwnedElements()))) {
                if (el instanceof IPackage && PKG_NAME.equals(el.getName())) {
                    me.delete(el);
                }
            }
            IPackage root = me.createPackage(project, PKG_NAME);

            for (Diag d : diags) {
                IPackage dgPkg = me.createPackage(root, d.name);
                IDiagram diagram = de.createClassDiagram(dgPkg, d.name);
                de.setDiagram(diagram);

                for (Node n : d.nodes.values()) {
                    IClass cls = n.isInterface ? me.createInterface(dgPkg, n.name) : me.createClass(dgPkg, n.name);
                    if (!n.isInterface && n.stereotype != null) {
                        cls.addStereotype(n.stereotype);
                    }
                    n.cls = cls;
                    INodePresentation p = de.createNodePresentation(cls, new Point2D.Double(n.x, n.y));
                    trySet(p, "auto_resize", "false");
                    if (n.isInterface) trySet(p, "notation_type", "normal");
                    trySet(p, "attribute_compartment_visibility", "false");
                    trySet(p, "operation_compartment_visibility", "false");
                    trySet(p, "stereotype_visibility", "true");
                    trySet(p, "fill.color", fillOf(n.kind));
                    trySet(p, "line.color", BORDER_COLOR);
                    trySet(p, "font.color", TEXT_COLOR);
                    trySet(p, "line.width", "1");
                    p.setWidth(BOX_W);
                    p.setHeight(BOX_H);
                    n.pres = p;
                }

                Router router = new Router(d.nodes.values());
                for (Edge e : d.edges) {
                    Node client = d.nodes.get(e.client);
                    Node supplier = d.nodes.get(e.supplier);
                    if (client == null || supplier == null) {
                        throw new IllegalStateException(d.name + ": relation node missing " + e.client + " -> " + e.supplier);
                    }
                    if ("R".equals(e.type)) {
                        IRealization real = me.createRealization(client.cls, supplier.cls, "");
                        ILinkPresentation lp = de.createLinkPresentation(real, client.pres, supplier.pres);
                        styleLink(lp);
                    } else {
                        // Astah 的 Dependency 第一个参数是 supplier，第二个是 client；箭头指向 supplier
                        IDependency dep = me.createDependency(supplier.cls, client.cls, "");
                        ILinkPresentation lp = de.createLinkPresentation(dep, supplier.pres, client.pres);
                        styleLink(lp);
                        List<Point2D> route = router.route(client, supplier);
                        if (route != null) {
                            trySet(lp, "line.shape", "line_right_angle");
                            lp.setAllPoints(route.toArray(new Point2D[route.size()]));
                        }
                    }
                }

                // 隐藏类图框架
                for (IPresentation pr : new ArrayList<IPresentation>(Arrays.asList(diagram.getPresentations()))) {
                    if (pr instanceof INodePresentation) {
                        String lab = pr.getLabel();
                        if ((lab != null && (lab.startsWith("pkg ") || lab.contains(d.name))) || pr.getModel() == diagram) {
                            trySet(pr, "visibility", "false");
                            try {
                                Object ip = internalPresentation(pr);
                                ip.getClass().getMethod("setVisibility", boolean.class).invoke(ip, false);
                            } catch (Throwable ignore) {}
                        }
                    }
                }
                System.out.println("OK - " + d.name + " (" + d.nodes.size() + " classes, " + d.edges.size() + " relations)");
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已生成 " + diags.size() + " 张业务类关系图并保存");
            System.exit(0);
        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    static void styleLink(ILinkPresentation lp) {
        trySet(lp, "line.color", EDGE_COLOR);
        trySet(lp, "font.color", "#222222");
        trySet(lp, "name_direction_visibility", "false");
        trySet(lp, "line.width", "1");
    }

    static String fillOf(String kind) {
        if ("C".equals(kind)) return "#DCEBFF";
        if ("S".equals(kind)) return "#FFF3BF";
        if ("I".equals(kind)) return "#DDF4E8";
        if ("M".equals(kind)) return "#E9DEFF";
        if ("U".equals(kind)) return "#FFE3C7";
        if ("A".equals(kind)) return "#D9E8FF";
        if ("AT".equals(kind)) return "#FFE8CC";
        if ("AS".equals(kind)) return "#F1E3FF";
        return "#FFFDF6";
    }

    static void trySet(IPresentation p, String key, String value) {
        try { p.setProperty(key, value); } catch (Throwable ignore) {}
    }

    static Object internalPresentation(IPresentation p) throws Exception {
        Class<?> c = p.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField("a");
                f.setAccessible(true);
                Object o = f.get(p);
                if (o != null) return o;
            } catch (NoSuchFieldException ignore) {}
            c = c.getSuperclass();
        }
        return null;
    }

    // ==================== 正交避障路由（仅对穿过其它类框的依赖使用） ====================

    static class Router {
        static final double CLEAR = 6.0;
        static final double OUT = 12.0;
        static final double BEND_COST = 18.0;
        static final double OVERLAP_COST = 120.0;
        static final double EPS = 0.01;

        final List<Node> nodes;
        final double[] xs, ys;
        final int nX, nY, nNodes;
        final boolean[] blocked;
        final Map<Long, Integer> usage = new HashMap<Long, Integer>();
        int[] dx = {1, 0, -1, 0}; // E S W N
        int[] dy = {0, 1, 0, -1};

        Router(java.util.Collection<Node> ns) {
            this.nodes = new ArrayList<Node>(ns);
            TreeSet<Double> sx = new TreeSet<Double>();
            TreeSet<Double> sy = new TreeSet<Double>();
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
            double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for (Node n : nodes) {
                double cx = n.x + BOX_W / 2.0;
                double cy = n.y + BOX_H / 2.0;
                sx.add(cx);
                sx.add(n.x - OUT);
                sx.add(n.x + BOX_W + OUT);
                sy.add(cy);
                sy.add(n.y - OUT);
                sy.add(n.y + BOX_H + OUT);
                minX = Math.min(minX, n.x);
                maxX = Math.max(maxX, n.x + BOX_W);
                minY = Math.min(minY, n.y);
                maxY = Math.max(maxY, n.y + BOX_H);
            }
            sx.add(minX - 30); sx.add(maxX + 30);
            sx.add(minX - 55); sx.add(maxX + 55);
            sy.add(minY - 30); sy.add(maxY + 30);
            sy.add(minY - 55); sy.add(maxY + 55);
            xs = toArray(sx);
            ys = toArray(sy);
            nX = xs.length;
            nY = ys.length;
            nNodes = nX * nY;
            blocked = new boolean[nNodes];
            for (int iy = 0; iy < nY; iy++) {
                for (int ix = 0; ix < nX; ix++) {
                    blocked[nodeId(ix, iy)] = isBlocked(xs[ix], ys[iy]);
                }
            }
        }

        double[] toArray(TreeSet<Double> set) {
            double[] a = new double[set.size()];
            int i = 0;
            for (Double d : set) a[i++] = d;
            return a;
        }

        int nodeId(int ix, int iy) { return iy * nX + ix; }

        boolean isBlocked(double x, double y) {
            for (Node n : nodes) {
                if (x > n.x - CLEAR && x < n.x + BOX_W + CLEAR
                        && y > n.y - CLEAR && y < n.y + BOX_H + CLEAR) {
                    return true;
                }
            }
            return false;
        }

        int indexOf(double[] arr, double v) {
            int lo = 0, hi = arr.length - 1;
            while (lo <= hi) {
                int mid = (lo + hi) >>> 1;
                double d = arr[mid] - v;
                if (Math.abs(d) < 1e-6) return mid;
                if (d < 0) lo = mid + 1; else hi = mid - 1;
            }
            return -1;
        }

        boolean segmentHitsOtherBox(double ax, double ay, double bx, double by, Node client, Node supplier) {
            for (Node n : nodes) {
                if (n == client || n == supplier) continue;
                if (segmentHitsRect(ax, ay, bx, by, n.x - 3, n.y - 3, BOX_W + 6, BOX_H + 6)) return true;
            }
            return false;
        }

        boolean segmentHitsRect(double ax, double ay, double bx, double by,
                                double rx, double ry, double rw, double rh) {
            double t0 = 0.0, t1 = 1.0;
            double dx = bx - ax, dy = by - ay;
            double[] p = {-dx, dx, -dy, dy};
            double[] q = {ax - rx, rx + rw - ax, ay - ry, ry + rh - ay};
            for (int i = 0; i < 4; i++) {
                if (Math.abs(p[i]) < 1e-12) {
                    if (q[i] < 0) return false;
                } else {
                    double r = q[i] / p[i];
                    if (p[i] < 0) {
                        if (r > t1) return false;
                        if (r > t0) t0 = r;
                    } else {
                        if (r < t0) return false;
                        if (r < t1) t1 = r;
                    }
                }
            }
            return t0 <= t1;
        }

        // 返回从 client 中心到 supplier 中心的正交折线；无需绕行时返回 null。
        List<Point2D> route(Node client, Node supplier) {
            double cax = client.x + BOX_W / 2.0, cay = client.y + BOX_H / 2.0;
            double cbx = supplier.x + BOX_W / 2.0, cby = supplier.y + BOX_H / 2.0;
            if (!segmentHitsOtherBox(cax, cay, cbx, cby, client, supplier)) return null;

            // 端口: 0 上, 1 右, 2 下, 3 左; 离开方向: N, E, S, W
            int[] outDirs = {3, 0, 1, 2};
            double[] scx = {cax, client.x + BOX_W + OUT, cax, client.x - OUT};
            double[] scy = {client.y - OUT, cay, client.y + BOX_H + OUT, cay};
            double[] tcx = {cbx, supplier.x + BOX_W + OUT, cbx, supplier.x - OUT};
            double[] tcy = {supplier.y - OUT, cby, supplier.y + BOX_H + OUT, cby};

            int[] tNode = new int[4];
            Map<Integer, Integer> targetIndex = new HashMap<Integer, Integer>();
            for (int k = 0; k < 4; k++) {
                int ix = indexOf(xs, tcx[k]);
                int iy = indexOf(ys, tcy[k]);
                if (ix < 0 || iy < 0) { tNode[k] = -1; continue; }
                int nid = nodeId(ix, iy);
                if (blocked[nid]) { tNode[k] = -1; continue; }
                tNode[k] = nid;
                targetIndex.put(nid, k);
            }

            int states = nNodes * 4;
            double[] gScore = new double[states];
            Arrays.fill(gScore, Double.POSITIVE_INFINITY);
            int[] parent = new int[states];
            Arrays.fill(parent, -2);
            boolean[] closed = new boolean[states];
            final double[] fScore = new double[states];
            Arrays.fill(fScore, Double.POSITIVE_INFINITY);
            PriorityQueue<Integer> open = new PriorityQueue<Integer>(new Comparator<Integer>() {
                public int compare(Integer a, Integer b) {
                    return Double.compare(fScore[a], fScore[b]);
                }
            });

            for (int k = 0; k < 4; k++) {
                int ix = indexOf(xs, scx[k]);
                int iy = indexOf(ys, scy[k]);
                if (ix < 0 || iy < 0) continue;
                int nid = nodeId(ix, iy);
                if (blocked[nid]) continue;
                int st = nid * 4 + outDirs[k];
                if (gScore[st] > 0) {
                    gScore[st] = 0;
                    fScore[st] = heuristic(xs[ix], ys[iy], tcx, tcy, tNode);
                    parent[st] = -1;
                    open.add(st);
                }
            }

            int goalState = -1;
            while (!open.isEmpty()) {
                int st = open.poll();
                if (closed[st]) continue;
                closed[st] = true;
                int nid = st / 4;
                int dir = st % 4;
                if (targetIndex.containsKey(nid)) {
                    goalState = st;
                    break;
                }
                int ix = nid % nX;
                int iy = nid / nX;
                for (int nd = 0; nd < 4; nd++) {
                    int nix = ix + dx[nd];
                    int niy = iy + dy[nd];
                    if (nix < 0 || nix >= nX || niy < 0 || niy >= nY) continue;
                    int nnid = nodeId(nix, niy);
                    if (blocked[nnid]) continue;
                    int nst = nnid * 4 + nd;
                    if (closed[nst]) continue;
                    double len = Math.abs(xs[nix] - xs[ix]) + Math.abs(ys[niy] - ys[iy]);
                    double cost = gScore[st] + len;
                    if (nd != dir) cost += BEND_COST;
                    Integer used = usage.get(segmentKey(nid, nnid));
                    if (used != null) cost += OVERLAP_COST * used;
                    if (cost + EPS < gScore[nst]) {
                        gScore[nst] = cost;
                        parent[nst] = st;
                        fScore[nst] = cost + heuristic(xs[nix], ys[niy], tcx, tcy, tNode);
                        open.add(nst);
                    }
                }
            }
            if (goalState < 0) return null;

            List<Integer> stateChain = new ArrayList<Integer>();
            int cur = goalState;
            while (cur != -1) {
                stateChain.add(cur);
                cur = parent[cur];
            }
            Collections.reverse(stateChain);
            List<Point2D> gridPts = new ArrayList<Point2D>();
            for (int st : stateChain) {
                int nid = st / 4;
                gridPts.add(new Point2D.Double(xs[nid % nX], ys[nid / nX]));
            }
            for (int i = 1; i < gridPts.size(); i++) {
                Point2D p = gridPts.get(i - 1), q = gridPts.get(i);
                int id1 = nodeId(indexOf(xs, p.getX()), indexOf(ys, p.getY()));
                int id2 = nodeId(indexOf(xs, q.getX()), indexOf(ys, q.getY()));
                long key = segmentKey(id1, id2);
                Integer old = usage.get(key);
                usage.put(key, old == null ? 1 : old + 1);
            }

            List<Point2D> geom = new ArrayList<Point2D>();
            geom.add(new Point2D.Double(cax, cay));
            geom.addAll(gridPts);
            geom.add(new Point2D.Double(cbx, cby));
            geom = simplify(geom);

            // Astah 的 link 点数组以 supplier（箭头端）为起点，因此反向输出
            Collections.reverse(geom);
            // 去掉与箭头端重合的冗余点
            return simplify(geom);
        }

        double heuristic(double x, double y, double[] tcx, double[] tcy, int[] tNode) {
            double best = Double.MAX_VALUE;
            for (int k = 0; k < 4; k++) {
                if (tNode[k] < 0) continue;
                best = Math.min(best, Math.abs(x - tcx[k]) + Math.abs(y - tcy[k]));
            }
            return best == Double.MAX_VALUE ? 0 : best;
        }

        long segmentKey(int a, int b) {
            if (a > b) { int t = a; a = b; b = t; }
            return ((long) a << 32) | (b & 0xffffffffL);
        }

        List<Point2D> simplify(List<Point2D> pts) {
            List<Point2D> out = new ArrayList<Point2D>();
            for (Point2D p : pts) {
                if (out.isEmpty() || out.get(out.size() - 1).distance(p) > 0.01) {
                    // 去掉与上一点重合的点
                    out.add(p);
                }
            }
            boolean changed = true;
            while (changed && out.size() >= 3) {
                changed = false;
                for (int i = 1; i < out.size() - 1; i++) {
                    Point2D a = out.get(i - 1), b = out.get(i), c = out.get(i + 1);
                    boolean sameX = Math.abs(a.getX() - b.getX()) < 0.01 && Math.abs(b.getX() - c.getX()) < 0.01;
                    boolean sameY = Math.abs(a.getY() - b.getY()) < 0.01 && Math.abs(b.getY() - c.getY()) < 0.01;
                    if (sameX || sameY) {
                        out.remove(i);
                        changed = true;
                        break;
                    }
                }
            }
            return out;
        }
    }

    // ==================== 五张图的类与关系（均按实际源码整理） ====================

    static void buildDiags() {
        // ==================== 1. 用户与权限业务类关系图 ====================
        Diag d = new Diag("用户与权限业务类关系图");
        double c1 = 40, c2 = 300, c3 = 560, c4 = 820, c5 = 1080;
        d.node("AuthController", "C", c1, 40);
        d.node("UserController", "C", c2, 40);
        d.node("FileUploadUtil", "U", c3, 40);
        d.node("UserAdminController", "C", c4, 40);
        d.node("PasswordUtil", "U", c5, 270);

        d.node("AuthService", "S", c1, 190);
        d.node("UserService", "S", c2, 190);
        d.node("RoleService", "S", c3, 190);
        d.node("UserRoleService", "S", c4, 190);
        d.node("DepartmentService", "S", c5, 190);

        d.node("AuthServiceImpl", "I", c1, 350);
        d.node("UserServiceImpl", "I", c2, 350);
        d.node("RoleServiceImpl", "I", c3, 350);
        d.node("UserRoleServiceImpl", "I", c4, 350);
        d.node("DepartmentServiceImpl", "I", c5, 350);

        d.node("UserMapper", "M", c2, 520);
        d.node("RoleMapper", "M", c3, 520);
        d.node("UserRoleMapper", "M", c4, 520);
        d.node("DepartmentMapper", "M", c5, 520);

        d.dep("AuthController", "AuthService");
        d.dep("UserController", "UserService");
        d.dep("UserController", "FileUploadUtil");
        d.dep("UserAdminController", "UserService");
        d.dep("UserAdminController", "RoleService");
        d.dep("UserAdminController", "UserRoleService");
        d.dep("UserAdminController", "DepartmentService");
        d.dep("UserAdminController", "PasswordUtil");

        d.real("AuthServiceImpl", "AuthService");
        d.real("UserServiceImpl", "UserService");
        d.real("RoleServiceImpl", "RoleService");
        d.real("UserRoleServiceImpl", "UserRoleService");
        d.real("DepartmentServiceImpl", "DepartmentService");

        d.dep("AuthServiceImpl", "UserMapper");
        d.dep("AuthServiceImpl", "UserService");
        d.dep("AuthServiceImpl", "PasswordUtil");
        d.dep("UserServiceImpl", "UserMapper");
        d.dep("UserServiceImpl", "DepartmentMapper");
        d.dep("UserServiceImpl", "RoleService");
        d.dep("UserServiceImpl", "PasswordUtil");
        d.dep("RoleServiceImpl", "RoleMapper");
        d.dep("RoleServiceImpl", "UserRoleMapper");
        d.dep("UserRoleServiceImpl", "UserRoleMapper");
        d.dep("DepartmentServiceImpl", "DepartmentMapper");
        diags.add(d);

        // ==================== 2. 讲座与基础数据业务类关系图 ====================
        d = new Diag("讲座与基础数据业务类关系图");
        double x1 = 40, x2 = 300, x3 = 560, x4 = 820, x5 = 1080, x6 = 1360;
        d.node("LectureCategoryController", "C", x1, 40);
        d.node("DepartmentController", "C", x2, 40);
        d.node("LectureController", "C", x3, 40);
        d.node("LocationController", "C", x4, 40);
        d.node("SchoolProfileController", "C", x5, 40);

        d.node("LectureCategoryService", "S", x1, 190);
        d.node("DepartmentService", "S", x2, 190);
        d.node("LectureService", "S", x3, 190);
        d.node("LocationService", "S", x4, 190);
        d.node("SchoolProfileService", "S", x5, 190);

        d.node("LectureCategoryServiceImpl", "I", x1, 350);
        d.node("DepartmentServiceImpl", "I", x2, 350);
        d.node("LectureServiceImpl", "I", x3, 350);
        d.node("LocationServiceImpl", "I", x4, 350);
        d.node("SchoolProfileServiceImpl", "I", x5, 350);

        d.node("LectureCategoryMapper", "M", x1, 520);
        d.node("DepartmentMapper", "M", x2, 520);
        d.node("LectureMapper", "M", x3, 520);
        d.node("LocationMapper", "M", x4, 520);
        d.node("SchoolProfileMapper", "M", x5, 520);

        // LectureServiceImpl 实际注入的跨业务 Service 接口
        d.node("RoleService", "S", x6, 240);
        d.node("UserService", "S", x6, 320);
        d.node("RegistrationService", "S", x6, 400);
        d.node("WebSocketService", "S", x6, 480);
        d.node("EmailService", "S", x6, 560);

        d.dep("LectureCategoryController", "LectureCategoryService");
        d.dep("DepartmentController", "DepartmentService");
        d.dep("LectureController", "LectureService");
        d.dep("LocationController", "LocationService");
        d.dep("SchoolProfileController", "SchoolProfileService");

        d.real("LectureCategoryServiceImpl", "LectureCategoryService");
        d.real("DepartmentServiceImpl", "DepartmentService");
        d.real("LectureServiceImpl", "LectureService");
        d.real("LocationServiceImpl", "LocationService");
        d.real("SchoolProfileServiceImpl", "SchoolProfileService");

        d.dep("LectureCategoryServiceImpl", "LectureCategoryMapper");
        d.dep("LectureCategoryServiceImpl", "LectureMapper");
        d.dep("DepartmentServiceImpl", "DepartmentMapper");
        d.dep("LectureServiceImpl", "LectureMapper");
        d.dep("LectureServiceImpl", "LectureCategoryService");
        d.dep("LectureServiceImpl", "LocationService");
        d.dep("LectureServiceImpl", "RoleService");
        d.dep("LectureServiceImpl", "UserService");
        d.dep("LectureServiceImpl", "RegistrationService");
        d.dep("LectureServiceImpl", "WebSocketService");
        d.dep("LectureServiceImpl", "EmailService");
        d.dep("LocationServiceImpl", "LocationMapper");
        d.dep("LocationServiceImpl", "LectureMapper");
        d.dep("LocationServiceImpl", "SchoolProfileService");
        d.dep("SchoolProfileServiceImpl", "SchoolProfileMapper");
        d.dep("SchoolProfileServiceImpl", "LocationMapper");
        diags.add(d);

        // ==================== 3. 报名、签到与评价业务类关系图 ====================
        d = new Diag("报名签到与评价业务类关系图");
        d.node("EvaluationController", "C", 40, 40);
        d.node("StatisticsController", "C", 300, 40);
        d.node("RegistrationController", "C", 560, 40);
        d.node("ReportController", "C", 900, 40);
        d.node("EasyExcel", "U", 1200, 40);

        d.node("EvaluationService", "S", 40, 230);
        d.node("StatisticsService", "S", 300, 230);
        d.node("RegistrationService", "S", 560, 230);
        d.node("LectureService", "S", 820, 230);
        d.node("UserService", "S", 1080, 230);
        d.node("WebSocketService", "S", 1340, 230);
        d.node("EmailService", "S", 1600, 230);

        d.node("EvaluationServiceImpl", "I", 40, 410);
        d.node("StatisticsServiceImpl", "I", 300, 410);
        d.node("RegistrationServiceImpl", "I", 560, 410);

        d.node("EvaluationMapper", "M", 40, 590);
        d.node("GeoUtil", "U", 300, 590);
        d.node("RegistrationMapper", "M", 560, 590);
        d.node("LectureMapper", "M", 820, 590);
        d.node("UserMapper", "M", 1080, 590);

        d.dep("RegistrationController", "RegistrationService");
        d.dep("RegistrationController", "EasyExcel");
        d.dep("EvaluationController", "EvaluationService");
        d.dep("StatisticsController", "StatisticsService");
        d.dep("ReportController", "RegistrationMapper");
        d.dep("ReportController", "EasyExcel");

        d.real("RegistrationServiceImpl", "RegistrationService");
        d.real("EvaluationServiceImpl", "EvaluationService");
        d.real("StatisticsServiceImpl", "StatisticsService");

        d.dep("RegistrationServiceImpl", "RegistrationMapper");
        d.dep("RegistrationServiceImpl", "LectureService");
        d.dep("RegistrationServiceImpl", "UserService");
        d.dep("RegistrationServiceImpl", "WebSocketService");
        d.dep("RegistrationServiceImpl", "EmailService");
        d.dep("RegistrationServiceImpl", "GeoUtil");
        d.dep("EvaluationServiceImpl", "EvaluationMapper");
        d.dep("EvaluationServiceImpl", "LectureMapper");
        d.dep("EvaluationServiceImpl", "UserMapper");
        d.dep("EvaluationServiceImpl", "RegistrationMapper");
        d.dep("StatisticsServiceImpl", "LectureService");
        d.dep("StatisticsServiceImpl", "RegistrationService");
        d.dep("StatisticsServiceImpl", "UserService");
        d.dep("StatisticsServiceImpl", "RegistrationMapper");
        diags.add(d);

        // ==================== 4. 审核与统计报表业务类关系图 ====================
        d = new Diag("审核与统计报表业务类关系图");
        d.node("LectureController", "C", 40, 40);
        d.node("StatisticsController", "C", 380, 40);
        d.node("ReportController", "C", 760, 40);
        d.node("EasyExcel", "U", 1040, 40);

        d.node("LectureService", "S", 40, 200);
        d.node("StatisticsService", "S", 380, 200);
        d.node("RegistrationService", "S", 700, 200);
        d.node("UserService", "S", 960, 200);

        d.node("LectureServiceImpl", "I", 40, 380);
        d.node("StatisticsServiceImpl", "I", 380, 380);

        d.node("LectureMapper", "M", 40, 560);
        d.node("RegistrationMapper", "M", 420, 560);

        d.dep("LectureController", "LectureService");
        d.real("LectureServiceImpl", "LectureService");
        d.dep("LectureServiceImpl", "LectureMapper");

        d.dep("StatisticsController", "StatisticsService");
        d.real("StatisticsServiceImpl", "StatisticsService");
        d.dep("StatisticsServiceImpl", "LectureService");
        d.dep("StatisticsServiceImpl", "RegistrationService");
        d.dep("StatisticsServiceImpl", "UserService");
        d.dep("StatisticsServiceImpl", "RegistrationMapper");
        d.dep("ReportController", "RegistrationMapper");
        d.dep("ReportController", "EasyExcel");
        diags.add(d);

        // ==================== 5. AI 助手与消息通知业务类关系图 ====================
        d = new Diag("AI助手与消息通知业务类关系图");

        d.node("AgentChatController", "C", 40, 40);
        d.node("PendingActionController", "C", 620, 40);
        d.node("AgentEngine", "A", 300, 150);

        d.node("AgentContext", "A", 40, 280);
        d.node("AgentToolRegistry", "A", 300, 280);
        d.node("ToolRouter", "A", 560, 280);
        d.node("AgentLlmClient", "A", 1080, 280);
        d.node("AgentRoleHelper", "A", 1340, 280);

        // 8 个 @AgentTool 工具类
        d.node("RegistrationTools", "AT", 40, 430);
        d.node("LectureSearchTools", "AT", 290, 430);
        d.node("LectureCreationTools", "AT", 540, 430);
        d.node("StatisticsTools", "AT", 790, 430);
        d.node("EvaluationAnalysisTools", "AT", 1040, 430);
        d.node("CapacityTools", "AT", 1290, 430);
        d.node("RoomRecommendationTools", "AT", 1540, 430);
        d.node("PromotionTools", "AT", 1790, 430);

        // 业务/Agent Service 与 Mapper
        d.node("RegistrationService", "S", 40, 600);
        d.node("UserRoleMapper", "M", 290, 600);
        d.node("PendingActionService", "S", 540, 600);
        d.node("RoleMapper", "M", 790, 600);
        d.node("EvaluationAnalysisService", "AS", 1040, 600);
        d.node("CapacityEstimationService", "AS", 1290, 600);
        d.node("RoomRecommendationService", "AS", 1540, 600);

        d.node("PendingActionServiceImpl", "I", 540, 760);
        d.node("LectureService", "S", 790, 760);
        d.node("WebSocketService", "S", 1040, 760);
        d.node("EmailService", "S", 1290, 760);
        d.node("UserService", "S", 1540, 760);

        d.node("PendingActionMapper", "M", 290, 930);
        d.node("LectureServiceImpl", "I", 790, 930);
        d.node("WebSocketServiceImpl", "I", 1040, 930);
        d.node("EmailServiceImpl", "I", 1290, 930);

        // 控制器 -> Agent / 待确认动作
        d.dep("AgentChatController", "AgentEngine");
        d.dep("AgentChatController", "AgentContext");
        d.dep("PendingActionController", "PendingActionService");

        // Agent 核心
        d.dep("AgentEngine", "AgentContext");
        d.dep("AgentEngine", "AgentToolRegistry");
        d.dep("AgentEngine", "ToolRouter");
        d.dep("AgentEngine", "AgentLlmClient");
        d.dep("AgentEngine", "AgentRoleHelper");
        d.dep("ToolRouter", "AgentToolRegistry");
        d.dep("AgentRoleHelper", "UserRoleMapper");
        d.dep("AgentRoleHelper", "RoleMapper");

        // AgentToolRegistry 扫描并反射执行 @AgentTool 工具类
        d.dep("AgentToolRegistry", "RegistrationTools");
        d.dep("AgentToolRegistry", "LectureSearchTools");
        d.dep("AgentToolRegistry", "LectureCreationTools");
        d.dep("AgentToolRegistry", "StatisticsTools");
        d.dep("AgentToolRegistry", "EvaluationAnalysisTools");
        d.dep("AgentToolRegistry", "CapacityTools");
        d.dep("AgentToolRegistry", "RoomRecommendationTools");
        d.dep("AgentToolRegistry", "PromotionTools");

        // 工具类调用对应业务 Service / Agent Service / 角色助手
        d.dep("RegistrationTools", "RegistrationService");
        d.dep("LectureCreationTools", "PendingActionService");
        d.dep("StatisticsTools", "AgentRoleHelper");
        d.dep("PromotionTools", "AgentLlmClient");
        d.dep("PromotionTools", "AgentRoleHelper");
        d.dep("EvaluationAnalysisTools", "EvaluationAnalysisService");
        d.dep("EvaluationAnalysisTools", "AgentRoleHelper");
        d.dep("CapacityTools", "CapacityEstimationService");
        d.dep("CapacityTools", "AgentRoleHelper");
        d.dep("RoomRecommendationTools", "RoomRecommendationService");
        d.dep("RoomRecommendationTools", "AgentRoleHelper");

        d.dep("CapacityEstimationService", "AgentLlmClient");
        d.dep("EvaluationAnalysisService", "AgentLlmClient");

        // 待确认动作
        d.real("PendingActionServiceImpl", "PendingActionService");
        d.dep("PendingActionServiceImpl", "PendingActionMapper");
        d.dep("PendingActionServiceImpl", "LectureService");
        d.dep("PendingActionServiceImpl", "AgentRoleHelper");

        // 业务服务通过接口调用消息通知
        d.real("LectureServiceImpl", "LectureService");
        d.dep("LectureServiceImpl", "WebSocketService");
        d.dep("LectureServiceImpl", "EmailService");

        d.real("WebSocketServiceImpl", "WebSocketService");
        d.dep("WebSocketServiceImpl", "EmailService");
        d.dep("WebSocketServiceImpl", "RegistrationService");
        d.dep("WebSocketServiceImpl", "UserService");

        d.real("EmailServiceImpl", "EmailService");
        diags.add(d);
    }
}
