import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.TreeSet;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IAssociation;
import com.change_vision.jude.api.inf.model.IAttribute;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IOperation;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.model.IRealization;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 在 bishe.asta 的「业务类关系图」包中生成 5 张业务处理类关系图。
 * 样式仿样例图：浅黄色类框、黑色边框、类名加粗、方法栏使用
 * + method(param : Type) : ReturnType，关联线为黑色实线箭头并标注 - 字段名。
 * 仅包含 Controller / Service 接口 / ServiceImpl / Mapper / 工具类 / Agent 类，不包含实体与 DTO。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenBusinessClassDiagrams.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenBusinessClassDiagrams ../bishe.asta
 */
public class GenBusinessClassDiagrams {

    static final String PKG_NAME = "业务类关系图";
    static final double BOX_W = 270.0;
    static final String FILL_COLOR = "#FFFDE0";
    static final String BORDER_COLOR = "#000000";
    static final String TEXT_COLOR = "#000000";

    static class Method {
        String name;
        String ret;
        List<String[]> params = new ArrayList<String[]>();

        String display() {
            StringBuilder sb = new StringBuilder();
            sb.append("+ ").append(name).append("(");
            for (int i = 0; i < params.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(params.get(i)[0]).append(" : ").append(params.get(i)[1]);
            }
            sb.append(") : ").append(ret);
            return sb.toString();
        }
    }

    static class Node {
        String name;
        boolean isInterface;
        double x, y;
        double w = BOX_W;
        double h;
        List<Method> methods = new ArrayList<Method>();
        IClass cls;
        INodePresentation pres;

        Node(String name, boolean isInterface, double x, double y) {
            this.name = name;
            this.isInterface = isInterface;
            this.x = x;
            this.y = y;
            this.h = minHeight();
        }

        void op(String spec) {
            String[] parts = spec.split("\\|", -1);
            Method m = new Method();
            m.name = parts[0].trim();
            m.ret = parts[1].trim();
            if (parts.length > 2 && parts[2].trim().length() > 0) {
                for (String p : parts[2].split(";")) {
                    int idx = p.indexOf(':');
                    if (idx < 0) throw new IllegalArgumentException("bad param: " + p);
                    m.params.add(new String[]{p.substring(0, idx).trim(), p.substring(idx + 1).trim()});
                }
            }
            methods.add(m);
            h = calcHeight();
        }

        double minHeight() {
            return isInterface ? 90.0 : 76.0;
        }

        double calcHeight() {
            int lines = 0;
            for (Method m : methods) {
                lines += wrappedLines(m.display(), 40);
            }
            double base = isInterface ? 66.0 : 56.0;
            return Math.max(minHeight(), base + lines * 17.0);
        }
    }

    static int wrappedLines(String text, int maxChars) {
        String[] words = text.split(" ");
        int lines = 1;
        int cur = 0;
        for (String word : words) {
            if (cur == 0) {
                int len = word.length();
                if (len > maxChars) {
                    lines += (len - 1) / maxChars;
                    cur = len % maxChars;
                    if (cur == 0) cur = maxChars;
                } else {
                    cur = len;
                }
            } else if (cur + 1 + word.length() <= maxChars) {
                cur += 1 + word.length();
            } else {
                lines++;
                int len = word.length();
                if (len > maxChars) {
                    lines += (len - 1) / maxChars;
                    cur = len % maxChars;
                    if (cur == 0) cur = maxChars;
                } else {
                    cur = len;
                }
            }
        }
        return lines;
    }

    static class Edge {
        String type; // A association (solid arrow with - field label), R realization
        String client;
        String supplier;
        String label;

        Edge(String type, String client, String supplier, String label) {
            this.type = type;
            this.client = client;
            this.supplier = supplier;
            this.label = label == null ? "" : label;
        }
    }

    static class Diag {
        String name;
        Map<String, Node> nodes = new LinkedHashMap<String, Node>();
        List<Edge> edges = new ArrayList<Edge>();

        Diag(String name) { this.name = name; }

        Node cls(String n, double x) {
            Node node = new Node(n, false, x, 0);
            if (nodes.containsKey(n)) throw new IllegalArgumentException("duplicate node " + n);
            nodes.put(n, node);
            return node;
        }

        Node itf(String n, double x) {
            Node node = new Node(n, true, x, 0);
            if (nodes.containsKey(n)) throw new IllegalArgumentException("duplicate node " + n);
            nodes.put(n, node);
            return node;
        }

        void field(String client, String supplier, String label) {
            edges.add(new Edge("A", client, supplier, label));
        }

        Node node(String n) { return nodes.get(n); }

        double maxHeight(String... names) {
            double m = 0;
            for (String n : names) m = Math.max(m, node(n).h);
            return m;
        }
    }

    static List<Diag> diags = new ArrayList<Diag>();

    static void placeRow(Diag d, double y, String... names) {
        for (String n : names) d.node(n).y = y;
    }

    static double nextRow(Diag d, double y, double gap, String... names) {
        placeRow(d, y, names);
        return y + d.maxHeight(names) + gap;
    }

    static double stackColumn(Diag d, double x, double y, double gap, String... names) {
        for (String n : names) {
            Node nd = d.node(n);
            nd.x = x;
            nd.y = y;
            y += nd.h + gap;
        }
        return y;
    }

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
                    for (Method m : n.methods) {
                        IOperation op = me.createOperation(cls, m.name, m.ret);
                        for (String[] p : m.params) {
                            me.createParameter(op, p[0], p[1]);
                        }
                    }
                    n.cls = cls;
                    INodePresentation p = de.createNodePresentation(cls, new Point2D.Double(n.x, n.y));
                    trySet(p, "auto_resize", "false");
                    if (n.isInterface) trySet(p, "notation_type", "normal");
                    trySet(p, "attribute_compartment_visibility", "false");
                    trySet(p, "operation_compartment_visibility", "true");
                    trySet(p, "stereotype_visibility", "true");
                    trySet(p, "fill.color", FILL_COLOR);
                    trySet(p, "line.color", BORDER_COLOR);
                    trySet(p, "font.color", TEXT_COLOR);
                    p.setWidth(n.w);
                    p.setHeight(n.h);
                    n.pres = p;
                }

                Router router = new Router(d.nodes.values());

                // 先创建实现关系（虚线空心三角），并将其竖直线纳入路由占用，减少关联线与之相交
                for (Edge e : d.edges) {
                    if (!"R".equals(e.type)) continue;
                    Node client = d.nodes.get(e.client);
                    Node supplier = d.nodes.get(e.supplier);
                    if (client == null || supplier == null) {
                        throw new IllegalStateException(d.name + ": relation node missing " + e.client + " -> " + e.supplier);
                    }
                    IRealization real = me.createRealization(client.cls, supplier.cls, "");
                    ILinkPresentation lp = de.createLinkPresentation(real, client.pres, supplier.pres);
                    styleLink(lp);
                    router.reserveRealization(client, supplier);
                }

                // 关联关系按距离由近到远路由，近边优先走直线，远边绕行并尽量避开已有线段
                List<Edge> assocEdges = new ArrayList<Edge>();
                for (Edge e : d.edges) {
                    if ("A".equals(e.type)) assocEdges.add(e);
                }
                Collections.sort(assocEdges, new Comparator<Edge>() {
                    public int compare(Edge a, Edge b) {
                        return Double.compare(centerDistance(d, a), centerDistance(d, b));
                    }
                });

                List<LabelInfo> labels = new ArrayList<LabelInfo>();
                List<List<Point2D>> allRoutes = new ArrayList<List<Point2D>>();
                for (Edge e : assocEdges) {
                    Node client = d.nodes.get(e.client);
                    Node supplier = d.nodes.get(e.supplier);
                    if (client == null || supplier == null) {
                        throw new IllegalStateException(d.name + ": relation node missing " + e.client + " -> " + e.supplier);
                    }
                    String assocName = e.label.length() == 0 ? "" : "- " + e.label;
                    IAssociation as = me.createAssociation(client.cls, supplier.cls, assocName, "", "");
                    try {
                        IAttribute[] ends = as.getMemberEnds();
                        ends[0].setNavigability("Unspecified");
                        ends[1].setNavigability("Navigable");
                    } catch (Throwable ignore) {}
                    ILinkPresentation lp = de.createLinkPresentation(as, client.pres, supplier.pres);
                    styleLink(lp);
                    List<Point2D> route = router.route(client, supplier);
                    if (route == null) {
                        route = new ArrayList<Point2D>();
                        route.add(center(client));
                        route.add(center(supplier));
                    }
                    trySet(lp, "line.shape", "line_right_angle");
                    lp.setAllPoints(route.toArray(new Point2D[route.size()]));
                    allRoutes.add(route);
                    if (e.label.length() > 0) {
                        labels.add(new LabelInfo(lp, "- " + e.label, route, client, supplier));
                    }
                }
                placeLabels(d, labels, allRoutes);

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
        trySet(lp, "line.color", BORDER_COLOR);
        trySet(lp, "font.color", TEXT_COLOR);
        trySet(lp, "name_direction_visibility", "false");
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

    static Point2D center(Node n) {
        return new Point2D.Double(n.x + n.w / 2.0, n.y + n.h / 2.0);
    }

    static double centerDistance(Diag d, Edge e) {
        Point2D a = center(d.node(e.client));
        Point2D b = center(d.node(e.supplier));
        return a.distance(b);
    }

    static boolean segHitsRect(double ax, double ay, double bx, double by,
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

    static boolean rectHitsNode(double rx, double ry, double rw, double rh, Node n, double margin) {
        return rx < n.x + n.w + margin && rx + rw > n.x - margin
                && ry < n.y + n.h + margin && ry + rh > n.y - margin;
    }

    static class LabelInfo {
        ILinkPresentation lp;
        String text;
        List<Point2D> route;
        Node client;
        Node supplier;

        LabelInfo(ILinkPresentation lp, String text, List<Point2D> route, Node client, Node supplier) {
            this.lp = lp;
            this.text = text;
            this.route = route;
            this.client = client;
            this.supplier = supplier;
        }
    }

    static void placeLabels(Diag d, List<LabelInfo> labels, List<List<Point2D>> allRoutes) {
        if (labels.isEmpty()) return;
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
        for (Node n : d.nodes.values()) {
            minX = Math.min(minX, n.x);
            maxX = Math.max(maxX, n.x + n.w);
            minY = Math.min(minY, n.y);
            maxY = Math.max(maxY, n.y + n.h);
        }
        List<double[]> placed = new ArrayList<double[]>();
        for (LabelInfo li : labels) {
            double w = li.text.length() * 7.0 + 12.0;
            double h = 17.0;
            double bestCost = Double.MAX_VALUE;
            double bestLeft = 0, bestTop = 0;
            double[] ts = {0.5, 0.35, 0.65, 0.25, 0.75, 0.15, 0.85};
            for (int i = 0; i + 1 < li.route.size(); i++) {
                Point2D a = li.route.get(i), b = li.route.get(i + 1);
                double len = a.distance(b);
                if (len < 10) continue;
                boolean horizontal = Math.abs(a.getY() - b.getY()) < 0.5;
                for (double t : ts) {
                    double px = a.getX() + (b.getX() - a.getX()) * t;
                    double py = a.getY() + (b.getY() - a.getY()) * t;
                    double[] offs;
                    if (horizontal) {
                        offs = new double[]{-13, 13, -22, 22, -32, 32};
                    } else {
                        offs = new double[]{-(w / 2 + 7), w / 2 + 7,
                                -(w / 2 + 16), w / 2 + 16,
                                -(w / 2 + 27), w / 2 + 27};
                    }
                    for (double off : offs) {
                        double cx = horizontal ? px : px + off;
                        double cy = horizontal ? py + off : py;
                        double left = cx - w / 2.0;
                        double top = cy - h / 2.0;
                        if (left < minX - 35 || left + w > maxX + 35 || top < minY - 35 || top + h > maxY + 35) continue;
                        boolean bad = false;
                        for (Node n : d.nodes.values()) {
                            if (rectHitsNode(left, top, w, h, n, 4)) { bad = true; break; }
                        }
                        if (bad) continue;
                        for (double[] r : placed) {
                            if (left < r[0] + r[2] + 4 && left + w > r[0] - 4
                                    && top < r[1] + r[3] + 4 && top + h > r[1] - 4) { bad = true; break; }
                        }
                        if (bad) continue;
                        int lineHits = 0;
                        for (List<Point2D> route : allRoutes) {
                            for (int j = 0; j + 1 < route.size(); j++) {
                                Point2D p = route.get(j), q = route.get(j + 1);
                                if (segHitsRect(p.getX(), p.getY(), q.getX(), q.getY(), left + 1, top + 1, w - 2, h - 2)) {
                                    lineHits++;
                                }
                            }
                        }
                        double cost = Math.abs(t - 0.5) * 35.0 + Math.abs(off) * 0.35 + lineHits * 600.0;
                        if (cost < bestCost) {
                            bestCost = cost;
                            bestLeft = left;
                            bestTop = top;
                        }
                    }
                }
            }
            if (bestCost == Double.MAX_VALUE) {
                Point2D a = li.route.get(0), b = li.route.get(li.route.size() - 1);
                bestLeft = (a.getX() + b.getX()) / 2.0 - w / 2.0;
                bestTop = (a.getY() + b.getY()) / 2.0 + 14.0;
            }
            trySet(li.lp, "name.point.x", String.valueOf(bestLeft));
            trySet(li.lp, "name.point.y", String.valueOf(bestTop));
            placed.add(new double[]{bestLeft, bestTop, w, h});
        }
    }

    static int countCrossings(Diag d, List<List<Point2D>> routes) {
        int count = 0;
        for (int i = 0; i < routes.size(); i++) {
            for (int j = i + 1; j < routes.size(); j++) {
                List<Point2D> a = routes.get(i), b = routes.get(j);
                for (int p = 0; p + 1 < a.size(); p++) {
                    Point2D a1 = a.get(p), a2 = a.get(p + 1);
                    boolean ah = Math.abs(a1.getY() - a2.getY()) < 0.5;
                    for (int q = 0; q + 1 < b.size(); q++) {
                        Point2D b1 = b.get(q), b2 = b.get(q + 1);
                        boolean bh = Math.abs(b1.getY() - b2.getY()) < 0.5;
                        if (ah == bh) continue;
                        double x, y;
                        if (ah) {
                            x = b1.getX();
                            y = a1.getY();
                            if (!between(x, a1.getX(), a2.getX()) || !between(y, b1.getY(), b2.getY())) continue;
                        } else {
                            x = a1.getX();
                            y = b1.getY();
                            if (!between(x, b1.getX(), b2.getX()) || !between(y, a1.getY(), a2.getY())) continue;
                        }
                        boolean inside = false;
                        for (Node n : d.nodes.values()) {
                            if (x > n.x + 1 && x < n.x + n.w - 1 && y > n.y + 1 && y < n.y + n.h - 1) {
                                inside = true;
                                break;
                            }
                        }
                        if (!inside) count++;
                    }
                }
            }
        }
        return count;
    }

    static boolean between(double v, double a, double b) {
        return v >= Math.min(a, b) - 0.5 && v <= Math.max(a, b) + 0.5;
    }

    // ==================== 正交避障路由（全部关联线均走正交线并尽量少交叉） ====================

    static class Router {
        static final double CLEAR = 6.0;
        static final double OUT = 12.0;
        static final double BEND_COST = 26.0;
        static final double OVERLAP_COST = 350.0;
        static final double CROSS_COST = 180.0;
        static final double TOUCH_COST = 18.0;
        static final double EPS = 0.01;

        final List<Node> nodes;
        final double[] xs, ys;
        final int nX, nY, nNodes;
        final boolean[] blocked;
        final int[] horzUse, vertUse;
        final Map<Long, Integer> segUse = new HashMap<Long, Integer>();
        int[] dx = {1, 0, -1, 0}; // E S W N
        int[] dy = {0, 1, 0, -1};

        Router(java.util.Collection<Node> ns) {
            this.nodes = new ArrayList<Node>(ns);
            TreeSet<Double> sx = new TreeSet<Double>();
            TreeSet<Double> sy = new TreeSet<Double>();
            double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
            double minY = Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
            for (Node n : nodes) {
                double cx = n.x + n.w / 2.0;
                double cy = n.y + n.h / 2.0;
                sx.add(cx);
                sx.add(n.x - OUT);
                sx.add(n.x + n.w + OUT);
                sy.add(cy);
                sy.add(n.y - OUT);
                sy.add(n.y + n.h + OUT);
                minX = Math.min(minX, n.x);
                maxX = Math.max(maxX, n.x + n.w);
                minY = Math.min(minY, n.y);
                maxY = Math.max(maxY, n.y + n.h);
            }
            sx.add(minX - 30); sx.add(maxX + 30);
            sx.add(minX - 55); sx.add(maxX + 55);
            sy.add(minY - 30); sy.add(maxY + 30);
            sy.add(minY - 55); sy.add(maxY + 55);
            xs = expand(toArray(sx), 16.0);
            ys = expand(toArray(sy), 16.0);
            nX = xs.length;
            nY = ys.length;
            nNodes = nX * nY;
            blocked = new boolean[nNodes];
            for (int iy = 0; iy < nY; iy++) {
                for (int ix = 0; ix < nX; ix++) {
                    blocked[nodeId(ix, iy)] = isBlocked(xs[ix], ys[iy]);
                }
            }
            horzUse = new int[nNodes];
            vertUse = new int[nNodes];
        }

        static double[] toArray(TreeSet<Double> set) {
            double[] a = new double[set.size()];
            int i = 0;
            for (Double d : set) a[i++] = d;
            return a;
        }

        static double[] expand(double[] arr, double minGap) {
            TreeSet<Double> set = new TreeSet<Double>();
            for (int i = 0; i < arr.length; i++) {
                set.add(arr[i]);
                if (i + 1 < arr.length && arr[i + 1] - arr[i] > minGap) {
                    set.add((arr[i] + arr[i + 1]) / 2.0);
                }
            }
            return toArray(set);
        }

        int nodeId(int ix, int iy) { return iy * nX + ix; }

        boolean isBlocked(double x, double y) {
            for (Node n : nodes) {
                if (x > n.x - CLEAR && x < n.x + n.w + CLEAR
                        && y > n.y - CLEAR && y < n.y + n.h + CLEAR) {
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

        // 将实现关系的竖直线计入占用，让关联线尽量不与其相交
        void reserveRealization(Node client, Node supplier) {
            double cx = client.x + client.w / 2.0;
            if (Math.abs(cx - (supplier.x + supplier.w / 2.0)) > 1.0) return;
            int ix = indexOf(xs, cx);
            if (ix < 0) return;
            double y1 = Math.min(client.y + client.h / 2.0, supplier.y + supplier.h / 2.0);
            double y2 = Math.max(client.y + client.h / 2.0, supplier.y + supplier.h / 2.0);
            for (int iy = 0; iy < nY; iy++) {
                if (ys[iy] < y1 || ys[iy] > y2) continue;
                int nid = nodeId(ix, iy);
                if (!blocked[nid]) vertUse[nid]++;
            }
        }

        double nodePenalty(int nid, int axis) {
            if (axis == 0) {
                return CROSS_COST * vertUse[nid] + TOUCH_COST * horzUse[nid];
            }
            return CROSS_COST * horzUse[nid] + TOUCH_COST * vertUse[nid];
        }

        // 返回 client 中心 -> supplier 中心的正交折线
        List<Point2D> route(Node client, Node supplier) {
            double cax = client.x + client.w / 2.0, cay = client.y + client.h / 2.0;
            double cbx = supplier.x + supplier.w / 2.0, cby = supplier.y + supplier.h / 2.0;

            int[] outDirs = {3, 0, 1, 2};
            double[] scx = {cax, client.x + client.w + OUT, cax, client.x - OUT};
            double[] scy = {client.y - OUT, cay, client.y + client.h + OUT, cay};
            double[] tcx = {cbx, supplier.x + supplier.w + OUT, cbx, supplier.x - OUT};
            double[] tcy = {supplier.y - OUT, cby, supplier.y + supplier.h + OUT, cby};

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
                int outAxis = (outDirs[k] == 0 || outDirs[k] == 2) ? 0 : 1;
                int st = nid * 4 + outDirs[k];
                double initCost = nodePenalty(nid, outAxis);
                if (initCost < gScore[st]) {
                    gScore[st] = initCost;
                    fScore[st] = initCost + heuristic(xs[ix], ys[iy], tcx, tcy, tNode);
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
                    int axis = (nd == 0 || nd == 2) ? 0 : 1;
                    double add = len + nodePenalty(nnid, axis);
                    if (nd != dir) add += BEND_COST;
                    Integer used = segUse.get(segmentKey(nid, nnid));
                    if (used != null) add += OVERLAP_COST * used;
                    double ng = gScore[st] + add;
                    if (ng + EPS < gScore[nst]) {
                        gScore[nst] = ng;
                        parent[nst] = st;
                        fScore[nst] = ng + heuristic(xs[nix], ys[niy], tcx, tcy, tNode);
                        open.add(nst);
                    }
                }
            }
            if (goalState < 0) {
                List<Point2D> fallback = new ArrayList<Point2D>();
                fallback.add(new Point2D.Double(cax, cay));
                fallback.add(new Point2D.Double(cbx, cby));
                return fallback;
            }

            List<Integer> stateChain = new ArrayList<Integer>();
            int cur = goalState;
            while (cur != -1) {
                stateChain.add(cur);
                cur = parent[cur];
            }
            Collections.reverse(stateChain);
            List<Point2D> gridPts = new ArrayList<Point2D>();
            List<Integer> gridIds = new ArrayList<Integer>();
            for (int st : stateChain) {
                int nid = st / 4;
                gridIds.add(nid);
                gridPts.add(new Point2D.Double(xs[nid % nX], ys[nid / nX]));
            }

            java.util.HashSet<Integer> usedH = new java.util.HashSet<Integer>();
            java.util.HashSet<Integer> usedV = new java.util.HashSet<Integer>();
            for (int i = 1; i < gridPts.size(); i++) {
                int id1 = gridIds.get(i - 1), id2 = gridIds.get(i);
                Point2D p = gridPts.get(i - 1), q = gridPts.get(i);
                long key = segmentKey(id1, id2);
                Integer old = segUse.get(key);
                segUse.put(key, old == null ? 1 : old + 1);
                if (Math.abs(p.getY() - q.getY()) < 0.5) {
                    usedH.add(id1);
                    usedH.add(id2);
                } else {
                    usedV.add(id1);
                    usedV.add(id2);
                }
            }
            for (Integer id : usedH) horzUse[id]++;
            for (Integer id : usedV) vertUse[id]++;

            List<Point2D> geom = new ArrayList<Point2D>();
            geom.add(new Point2D.Double(cax, cay));
            geom.addAll(gridPts);
            geom.add(new Point2D.Double(cbx, cby));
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
    // ==================== 五张图的类、方法与关系（均按实际源码整理） ====================

    static void buildDiags() {
        double x1 = 40, x2 = 355, x3 = 670, x4 = 985, x5 = 1300, x6 = 1615, x7 = 1930, x8 = 2245;
        double y;

        // ==================== 1. 用户与权限业务类关系图 ====================
        Diag d = new Diag("用户与权限业务类关系图");
        Node n;
        n = d.cls("AuthController", x1);
        n.op("login|Result<Map<String, String>>|loginDTO:LoginDTO");
        n = d.cls("UserController", x2);
        n.op("getUserInfo|Result<UserInfoDTO>|");
        n = d.cls("FileUploadUtil", x3);
        n.op("saveFile|String|file:MultipartFile;targetDir:String");
        n = d.cls("UserAdminController", x4);
        n.op("add|Result<Void>|role:String;user:User");
        n = d.cls("PasswordUtil", x3);
        n.op("encode|String|password:String");

        n = d.itf("AuthService", x1);
        n.op("login|String|username:String;password:String");
        n = d.itf("UserService", x2);
        n.op("login|String|username:String;password:String");
        n = d.itf("DepartmentService", x3);
        n.op("getAllDepartments|List<Department>|");
        n = d.itf("RoleService", x4);
        n.op("getRolesByUserId|List<Role>|userId:Long");
        n = d.itf("UserRoleService", x5);
        n.op("save|boolean|entity:UserRole");

        n = d.cls("AuthServiceImpl", x1);
        n.op("login|String|username:String;password:String");
        n = d.cls("UserServiceImpl", x2);
        n.op("login|String|username:String;password:String");
        n = d.cls("DepartmentServiceImpl", x3);
        n.op("getAllDepartments|List<Department>|");
        n = d.cls("RoleServiceImpl", x4);
        n.op("getRolesByUserId|List<Role>|userId:Long");
        n = d.cls("UserRoleServiceImpl", x5);
        n.op("save|boolean|entity:UserRole");

        n = d.itf("UserMapper", x2);
        n.op("selectByUsername|User|username:String");
        n = d.itf("DepartmentMapper", x3);
        n.op("selectById|Department|id:Serializable");
        n = d.itf("RoleMapper", x4);
        n.op("selectById|Role|id:Serializable");
        n = d.itf("UserRoleMapper", x5);
        n.op("selectRoleIdsByUserId|List<Long>|userId:Long");

        placeRow(d, 40, "AuthController", "UserController", "FileUploadUtil", "UserAdminController");
        double y1 = 40 + d.maxHeight("AuthController", "UserController", "FileUploadUtil", "UserAdminController") + 75;
        placeRow(d, y1, "AuthService", "UserService", "DepartmentService", "RoleService", "UserRoleService");
        double y2 = y1 + d.maxHeight("AuthService", "UserService", "DepartmentService", "RoleService", "UserRoleService") + 185;
        placeRow(d, y2, "AuthServiceImpl", "UserServiceImpl", "DepartmentServiceImpl", "RoleServiceImpl", "UserRoleServiceImpl");
        double y3 = y2 + d.maxHeight("AuthServiceImpl", "UserServiceImpl", "DepartmentServiceImpl", "RoleServiceImpl", "UserRoleServiceImpl") + 75;
        placeRow(d, y3, "UserMapper", "DepartmentMapper", "RoleMapper", "UserRoleMapper");
        d.node("PasswordUtil").y = y1 + d.maxHeight("AuthService", "UserService", "DepartmentService", "RoleService", "UserRoleService") + 45;

        d.field("AuthController", "AuthService", "authService");
        d.field("UserController", "UserService", "userService");
        d.field("UserController", "FileUploadUtil", "");
        d.field("UserAdminController", "UserService", "userService");
        d.field("UserAdminController", "DepartmentService", "departmentService");
        d.field("UserAdminController", "RoleService", "roleService");
        d.field("UserAdminController", "UserRoleService", "userRoleService");
        d.field("UserAdminController", "PasswordUtil", "");

        d.edges.add(new Edge("R", "AuthServiceImpl", "AuthService", ""));
        d.edges.add(new Edge("R", "UserServiceImpl", "UserService", ""));
        d.edges.add(new Edge("R", "DepartmentServiceImpl", "DepartmentService", ""));
        d.edges.add(new Edge("R", "RoleServiceImpl", "RoleService", ""));
        d.edges.add(new Edge("R", "UserRoleServiceImpl", "UserRoleService", ""));

        d.field("AuthServiceImpl", "UserMapper", "userMapper");
        d.field("AuthServiceImpl", "UserService", "userService");
        d.field("AuthServiceImpl", "PasswordUtil", "");
        d.field("UserServiceImpl", "UserMapper", "baseMapper");
        d.field("UserServiceImpl", "DepartmentMapper", "departmentMapper");
        d.field("UserServiceImpl", "RoleService", "roleService");
        d.field("UserServiceImpl", "PasswordUtil", "");
        d.field("DepartmentServiceImpl", "DepartmentMapper", "baseMapper");
        d.field("RoleServiceImpl", "RoleMapper", "baseMapper");
        d.field("RoleServiceImpl", "UserRoleMapper", "userRoleMapper");
        d.field("UserRoleServiceImpl", "UserRoleMapper", "baseMapper");
        diags.add(d);
        // ==================== 2. 讲座与基础数据业务类关系图 ====================
        d = new Diag("讲座与基础数据业务类关系图");
        n = d.cls("LectureCategoryController", x1);
        n.op("list|Result<List<LectureCategory>>|");
        n = d.cls("LectureController", x2);
        n.op("publish|Result<Void>|lecture:Lecture");
        n = d.cls("LocationController", x3);
        n.op("createLocation|Result<Void>|location:Location");
        n = d.cls("SchoolProfileController", x4);
        n.op("getAllProfiles|Result<List<SchoolProfile>>|");
        n = d.cls("DepartmentController", x5);
        n.op("getAllDepartments|Result<List<Department>>|");

        n = d.itf("LectureCategoryService", x1);
        n.op("createCategory|LectureCategory|category:LectureCategory");
        n = d.itf("LectureService", x2);
        n.op("publish|void|lecture:Lecture");
        n = d.itf("LocationService", x3);
        n.op("createLocation|void|location:Location");
        n = d.itf("SchoolProfileService", x4);
        n.op("getBySchoolName|SchoolProfile|schoolName:String");
        n = d.itf("DepartmentService", x5);
        n.op("getAllDepartments|List<Department>|");

        n = d.cls("LectureCategoryServiceImpl", x1);
        n.op("createCategory|LectureCategory|category:LectureCategory");
        n = d.cls("LectureServiceImpl", x2);
        n.op("publish|void|lecture:Lecture");
        n = d.cls("LocationServiceImpl", x3);
        n.op("deleteLocation|void|id:Long");
        n = d.cls("SchoolProfileServiceImpl", x4);
        n.op("getBySchoolName|SchoolProfile|schoolName:String");
        n = d.cls("DepartmentServiceImpl", x5);
        n.op("getAllDepartments|List<Department>|");

        n = d.itf("LectureCategoryMapper", x1);
        n.op("selectById|LectureCategory|id:Serializable");
        n = d.itf("LectureMapper", x2);
        n.op("updateAuditStatus|int|lectureId:Long;auditStatus:Integer");
        n = d.itf("LocationMapper", x3);
        n.op("selectByName|Location|name:String");
        n = d.itf("SchoolProfileMapper", x4);
        n.op("selectById|SchoolProfile|id:Serializable");
        n = d.itf("DepartmentMapper", x5);
        n.op("selectById|Department|id:Serializable");

        y = 40;
        y = nextRow(d, y, 75, "LectureCategoryController", "LectureController", "LocationController", "SchoolProfileController", "DepartmentController");
        y = nextRow(d, y, 80, "LectureCategoryService", "LectureService", "LocationService", "SchoolProfileService", "DepartmentService");
        y = nextRow(d, y, 80, "LectureCategoryServiceImpl", "LectureServiceImpl", "LocationServiceImpl", "SchoolProfileServiceImpl", "DepartmentServiceImpl");
        nextRow(d, y, 80, "LectureCategoryMapper", "LectureMapper", "LocationMapper", "SchoolProfileMapper", "DepartmentMapper");

        d.field("LectureCategoryController", "LectureCategoryService", "lectureCategoryService");
        d.field("LectureController", "LectureService", "lectureService");
        d.field("LocationController", "LocationService", "locationService");
        d.field("SchoolProfileController", "SchoolProfileService", "schoolProfileService");
        d.field("DepartmentController", "DepartmentService", "departmentService");

        d.edges.add(new Edge("R", "LectureCategoryServiceImpl", "LectureCategoryService", ""));
        d.edges.add(new Edge("R", "LectureServiceImpl", "LectureService", ""));
        d.edges.add(new Edge("R", "LocationServiceImpl", "LocationService", ""));
        d.edges.add(new Edge("R", "SchoolProfileServiceImpl", "SchoolProfileService", ""));
        d.edges.add(new Edge("R", "DepartmentServiceImpl", "DepartmentService", ""));

        d.field("LectureCategoryServiceImpl", "LectureCategoryMapper", "baseMapper");
        d.field("LectureCategoryServiceImpl", "LectureMapper", "lectureMapper");
        d.field("LectureServiceImpl", "LectureMapper", "baseMapper");
        d.field("LectureServiceImpl", "LectureCategoryService", "lectureCategoryService");
        d.field("LectureServiceImpl", "LocationService", "locationService");
        d.field("LocationServiceImpl", "LocationMapper", "baseMapper");
        d.field("LocationServiceImpl", "LectureMapper", "lectureMapper");
        d.field("LocationServiceImpl", "SchoolProfileService", "schoolProfileService");
        d.field("SchoolProfileServiceImpl", "SchoolProfileMapper", "baseMapper");
        d.field("SchoolProfileServiceImpl", "LocationMapper", "locationMapper");
        d.field("DepartmentServiceImpl", "DepartmentMapper", "baseMapper");
        diags.add(d);
        // ==================== 3. 报名、签到与评价业务类关系图 ====================
        d = new Diag("报名签到与评价业务类关系图");
        n = d.cls("EvaluationController", x1);
        n.op("create|Result<Void>|evaluation:Evaluation");
        n = d.cls("StatisticsController", x2);
        n.op("getStudentStatistics|Result<StudentStatisticsDTO>|userId:Long");
        n = d.cls("RegistrationController", x3);
        n.op("register|Result<Void>|userId:Long;lectureId:Long");
        n = d.cls("EasyExcel", x4);
        n.op("write|ExcelWriter|outputStream:OutputStream;head:Class<?>");
        n = d.cls("ReportController", x5);
        n.op("lectureReport|Result<List<LectureReportRow>>|");

        n = d.itf("EvaluationService", x1);
        n.op("createEvaluation|void|evaluation:Evaluation");
        n = d.itf("StatisticsService", x2);
        n.op("getStudentStatistics|StudentStatisticsDTO|userId:Long");
        n = d.itf("RegistrationService", x3);
        n.op("register|void|userId:Long;lectureId:Long");
        n = d.itf("WebSocketService", x4);
        n.op("sendToUser|void|message:WebSocketMessage");
        n = d.itf("EmailService", x5);
        n.op("sendSimpleEmail|void|to:String;subject:String;content:String");
        n = d.itf("LectureService", x6);
        n.op("getById|Lecture|id:Long");
        n = d.itf("UserService", x7);
        n.op("getUserInfo|UserInfoDTO|userId:Long");

        n = d.cls("EvaluationServiceImpl", x1);
        n.op("createEvaluation|void|evaluation:Evaluation");
        n = d.cls("StatisticsServiceImpl", x2);
        n.op("getStudentStatistics|StudentStatisticsDTO|userId:Long");
        n = d.cls("RegistrationServiceImpl", x3);
        n.op("register|void|userId:Long;lectureId:Long");

        n = d.itf("EvaluationMapper", x1);
        n.op("selectById|Evaluation|id:Serializable");
        n = d.cls("GeoUtil", x2);
        n.op("distanceMeters|double|lat1:double;lng1:double;lat2:double;lng2:double");
        n = d.itf("RegistrationMapper", x3);
        n.op("selectLectureReport|List<LectureReportRow>|limit:int");
        n = d.itf("LectureMapper", x4);
        n.op("updateRegisteredCount|int|lectureId:Long;count:int");
        n = d.itf("UserMapper", x5);
        n.op("selectByUsername|User|username:String");

        y = 40;
        y = nextRow(d, y, 75, "EvaluationController", "StatisticsController", "RegistrationController", "EasyExcel", "ReportController");
        y = nextRow(d, y, 80, "EvaluationService", "StatisticsService", "RegistrationService", "WebSocketService", "EmailService", "LectureService", "UserService");
        y = nextRow(d, y, 80, "EvaluationServiceImpl", "StatisticsServiceImpl", "RegistrationServiceImpl");
        nextRow(d, y, 80, "EvaluationMapper", "GeoUtil", "RegistrationMapper", "LectureMapper", "UserMapper");

        d.field("EvaluationController", "EvaluationService", "evaluationService");
        d.field("StatisticsController", "StatisticsService", "statisticsService");
        d.field("RegistrationController", "RegistrationService", "registrationService");
        d.field("RegistrationController", "EasyExcel", "");
        d.field("ReportController", "RegistrationMapper", "registrationMapper");
        d.field("ReportController", "EasyExcel", "");

        d.edges.add(new Edge("R", "EvaluationServiceImpl", "EvaluationService", ""));
        d.edges.add(new Edge("R", "StatisticsServiceImpl", "StatisticsService", ""));
        d.edges.add(new Edge("R", "RegistrationServiceImpl", "RegistrationService", ""));

        d.field("EvaluationServiceImpl", "EvaluationMapper", "baseMapper");
        d.field("EvaluationServiceImpl", "LectureMapper", "lectureMapper");
        d.field("EvaluationServiceImpl", "UserMapper", "userMapper");
        d.field("EvaluationServiceImpl", "RegistrationMapper", "registrationMapper");
        d.field("StatisticsServiceImpl", "LectureService", "lectureService");
        d.field("StatisticsServiceImpl", "RegistrationService", "registrationService");
        d.field("StatisticsServiceImpl", "UserService", "userService");
        d.field("StatisticsServiceImpl", "RegistrationMapper", "registrationMapper");
        d.field("RegistrationServiceImpl", "RegistrationMapper", "baseMapper");
        d.field("RegistrationServiceImpl", "LectureService", "lectureService");
        d.field("RegistrationServiceImpl", "WebSocketService", "webSocketService");
        d.field("RegistrationServiceImpl", "EmailService", "emailService");
        d.field("RegistrationServiceImpl", "GeoUtil", "");
        diags.add(d);
        // ==================== 4. 审核与统计报表业务类关系图 ====================
        d = new Diag("审核与统计报表业务类关系图");
        n = d.cls("LectureController", x1);
        n.op("audit|Result<Void>|id:Long;pass:Boolean;reason:String");
        n = d.cls("StatisticsController", x2);
        n.op("getStudentStatistics|Result<StudentStatisticsDTO>|userId:Long");
        n = d.cls("ReportController", x3);
        n.op("lectureReport|Result<List<LectureReportRow>>|");
        n = d.cls("EasyExcel", x4);
        n.op("write|ExcelWriter|outputStream:OutputStream;head:Class<?>");

        n = d.itf("LectureService", x1);
        n.op("auditLecture|void|id:Long;pass:boolean;reason:String");
        n = d.itf("StatisticsService", x2);
        n.op("getStudentStatistics|StudentStatisticsDTO|userId:Long");
        n = d.itf("RegistrationService", x3);
        n.op("register|void|userId:Long;lectureId:Long");
        n = d.itf("UserService", x4);
        n.op("getUserInfo|UserInfoDTO|userId:Long");

        n = d.cls("LectureServiceImpl", x1);
        n.op("auditLecture|void|id:Long;pass:boolean;reason:String");
        n = d.cls("StatisticsServiceImpl", x2);
        n.op("getStudentStatistics|StudentStatisticsDTO|userId:Long");

        n = d.itf("LectureMapper", x1);
        n.op("updateAuditStatus|int|lectureId:Long;auditStatus:Integer");
        n = d.itf("RegistrationMapper", x2);
        n.op("selectLectureReport|List<LectureReportRow>|limit:int");

        y = 40;
        y = nextRow(d, y, 75, "LectureController", "StatisticsController", "ReportController", "EasyExcel");
        y = nextRow(d, y, 80, "LectureService", "StatisticsService", "RegistrationService", "UserService");
        y = nextRow(d, y, 80, "LectureServiceImpl", "StatisticsServiceImpl");
        nextRow(d, y, 80, "LectureMapper", "RegistrationMapper");

        d.field("LectureController", "LectureService", "lectureService");
        d.field("StatisticsController", "StatisticsService", "statisticsService");
        d.field("ReportController", "RegistrationMapper", "registrationMapper");
        d.field("ReportController", "EasyExcel", "");

        d.edges.add(new Edge("R", "LectureServiceImpl", "LectureService", ""));
        d.edges.add(new Edge("R", "StatisticsServiceImpl", "StatisticsService", ""));

        d.field("LectureServiceImpl", "LectureMapper", "baseMapper");
        d.field("StatisticsServiceImpl", "LectureService", "lectureService");
        d.field("StatisticsServiceImpl", "RegistrationService", "registrationService");
        d.field("StatisticsServiceImpl", "UserService", "userService");
        d.field("StatisticsServiceImpl", "RegistrationMapper", "registrationMapper");
        diags.add(d);

        // ==================== 5. AI 助手与消息通知业务类关系图 ====================
        d = new Diag("AI助手与消息通知业务类关系图");
        n = d.cls("AgentChatController", x1);
        n.op("chat|Result<AgentChatResponse>|request:AgentChatRequest");
        n = d.cls("PendingActionController", x2);
        n.op("confirm|Result<PendingActionResponse>|id:Long");

        n = d.cls("AgentEngine", x3);
        n.op("chat|ChatResult|userId:Long;userMessage:String");
        n = d.cls("AgentContext", x1);
        n.op("setUserId|void|userId:Long");
        n = d.cls("ToolRouter", x3);
        n.op("route|List<ToolDefinition>|all:List<ToolDefinition>;message:String;roles:Set<String>");
        n = d.cls("AgentToolRegistry", x4);
        n.op("scan|void|");
        n = d.cls("AgentLlmClient", x5);
        n.op("chat|ChatResponse|messages:List<ChatMessage>;tools:List<ToolSpecification>");
        n = d.cls("AgentRoleHelper", x6);
        n.op("rolesOf|Set<String>|userId:Long");

        n = d.cls("RegistrationTools", x1);
        n.op("getMyRegistrations|String|");
        n = d.cls("LectureSearchTools", x2);
        n.op("searchLectures|String|keyword:String;speaker:String");
        n = d.cls("LectureCreationTools", x3);
        n.op("prepareLectureCancel|String|lectureId:Long;reason:String");
        n = d.cls("StatisticsTools", x4);
        n.op("queryStatistics|String|metric:String");
        n = d.cls("EvaluationAnalysisTools", x5);
        n.op("analyzeEvaluations|String|lectureId:Long");
        n = d.cls("CapacityTools", x6);
        n.op("estimateCapacity|String|title:String;summary:String;lecturer:String;category:String;schoolName:String");
        n = d.cls("RoomRecommendationTools", x7);
        n.op("recommendRoom|String|capacity:Integer;startTime:String;durationMinutes:Integer;schoolName:String");
        n = d.cls("PromotionTools", x8);
        n.op("generatePromotion|String|lectureId:Long");

        n = d.itf("RegistrationService", x1);
        n.op("register|void|userId:Long;lectureId:Long");
        n = d.itf("PendingActionService", x3);
        n.op("prepareLectureCreation|PendingActionResponse|userId:Long;draft:Lecture");
        n = d.itf("EvaluationAnalysisService", x5);
        n.op("analyze|String|lecture:Lecture;prepared:PreparedData;batches:List<List<Evaluation>>;listener:ProgressListener");
        n = d.cls("CapacityEstimationService", x6);
        n.op("estimateWithLlm|EstimateResult|title:String;summary:String;lecturer:String;category:String;schoolName:String");
        n = d.cls("RoomRecommendationService", x7);
        n.op("recommend|RecommendResult|capacity:int;startTime:LocalDateTime;durationMinutes:int;schoolName:String;topN:int");

        n = d.cls("PendingActionServiceImpl", x3);
        n.op("confirm|PendingActionResponse|userId:Long;actionId:Long");
        n = d.itf("LectureService", x4);
        n.op("publish|void|lecture:Lecture");
        n = d.itf("WebSocketService", x5);
        n.op("sendToUser|void|message:WebSocketMessage");
        n = d.itf("EmailService", x6);
        n.op("sendSimpleEmail|void|to:String;subject:String;content:String");

        n = d.itf("PendingActionMapper", x2);
        n.op("selectById|PendingAction|id:Serializable");
        n = d.cls("LectureServiceImpl", x4);
        n.op("publish|void|lecture:Lecture");
        n = d.cls("WebSocketServiceImpl", x5);
        n.op("sendToUser|void|message:WebSocketMessage");
        n = d.cls("EmailServiceImpl", x6);
        n.op("sendSimpleEmail|void|to:String;subject:String;content:String");

        y = 40;
        y = nextRow(d, y, 70, "AgentChatController", "PendingActionController");
        y = nextRow(d, y, 70, "AgentEngine");
        y = nextRow(d, y, 75, "AgentContext", "ToolRouter", "AgentToolRegistry", "AgentLlmClient", "AgentRoleHelper");
        y = nextRow(d, y, 75, "RegistrationTools", "LectureSearchTools", "LectureCreationTools", "StatisticsTools",
                "EvaluationAnalysisTools", "CapacityTools", "RoomRecommendationTools", "PromotionTools");
        y = nextRow(d, y, 75, "RegistrationService", "PendingActionService", "EvaluationAnalysisService",
                "CapacityEstimationService", "RoomRecommendationService");
        y = nextRow(d, y, 80, "PendingActionServiceImpl", "LectureService", "WebSocketService", "EmailService");
        nextRow(d, y, 80, "PendingActionMapper", "LectureServiceImpl", "WebSocketServiceImpl", "EmailServiceImpl");

        d.field("AgentChatController", "AgentEngine", "agentEngine");
        d.field("AgentChatController", "AgentContext", "");
        d.field("PendingActionController", "PendingActionService", "pendingActionService");

        d.field("AgentEngine", "AgentContext", "");
        d.field("AgentEngine", "AgentToolRegistry", "registry");
        d.field("AgentEngine", "ToolRouter", "toolRouter");
        d.field("AgentEngine", "AgentLlmClient", "llmClient");
        d.field("AgentEngine", "AgentRoleHelper", "roleHelper");
        d.field("ToolRouter", "AgentToolRegistry", "");

        d.field("AgentToolRegistry", "RegistrationTools", "");
        d.field("AgentToolRegistry", "LectureSearchTools", "");
        d.field("AgentToolRegistry", "LectureCreationTools", "");
        d.field("AgentToolRegistry", "StatisticsTools", "");
        d.field("AgentToolRegistry", "EvaluationAnalysisTools", "");
        d.field("AgentToolRegistry", "CapacityTools", "");
        d.field("AgentToolRegistry", "RoomRecommendationTools", "");
        d.field("AgentToolRegistry", "PromotionTools", "");

        d.field("RegistrationTools", "RegistrationService", "registrationService");
        d.field("LectureCreationTools", "PendingActionService", "pendingActionService");
        d.field("PromotionTools", "AgentLlmClient", "llmClient");
        d.field("EvaluationAnalysisTools", "EvaluationAnalysisService", "analysisService");
        d.field("CapacityTools", "CapacityEstimationService", "service");
        d.field("RoomRecommendationTools", "RoomRecommendationService", "service");

        d.field("CapacityEstimationService", "AgentLlmClient", "llmClient");
        d.field("EvaluationAnalysisService", "AgentLlmClient", "llmClient");

        d.edges.add(new Edge("R", "PendingActionServiceImpl", "PendingActionService", ""));
        d.field("PendingActionServiceImpl", "PendingActionMapper", "baseMapper");
        d.field("PendingActionServiceImpl", "LectureService", "lectureService");

        d.edges.add(new Edge("R", "LectureServiceImpl", "LectureService", ""));
        d.field("LectureServiceImpl", "WebSocketService", "webSocketService");
        d.field("LectureServiceImpl", "EmailService", "emailService");

        d.edges.add(new Edge("R", "WebSocketServiceImpl", "WebSocketService", ""));
        d.edges.add(new Edge("R", "EmailServiceImpl", "EmailService", ""));
        diags.add(d);
    }
}