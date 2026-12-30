import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 将「ER图 → 系统ER图」重排为紧凑布局并放大字号。
 * 画布 1231x836 -> 约1020x830；属性字号 12->16，实体名 12->18。
 * 全部旧连线删除后按新位置重建。
 */
public class RecompactER {

    static final String[][] ENTITIES = {
        {"用户",   "390", "70"},
        {"系别",   "115", "70"},
        {"角色",   "115", "300"},
        {"权限",   "130", "560"},
        {"讲座",   "620", "230"},
        {"讲座分类", "680", "75"},
        {"地点",   "700", "430"},
        {"报名记录", "390", "320"},
        {"评价",   "390", "560"},
    };

    static final String[][] ATTRS = {
        {"用户ID",   "用户",   "250", "25"},
        {"登录账号",  "用户",   "390", "24"},
        {"真实姓名",  "用户",   "515", "30"},
        {"系别ID",   "系别",   "60",  "24"},
        {"系别名称",  "系别",   "165", "22"},
        {"系别描述",  "系别",   "60",  "185"},
        {"角色ID",   "角色",   "60",  "245"},
        {"角色名称",  "角色",   "60",  "345"},
        {"角色描述",  "角色",   "205", "365"},
        {"权限ID",   "权限",   "55",  "625"},
        {"权限编码",  "权限",   "165", "660"},
        {"权限名称",  "权限",   "280", "655"},
        {"讲座ID",   "讲座",   "750", "185"},
        {"标题",     "讲座",   "620", "178"},
        {"讲座时间",  "讲座",   "830", "320"},
        {"分类ID",   "讲座分类", "640", "22"},
        {"分类名称",  "讲座分类", "755", "18"},
        {"层级",     "讲座分类", "795", "115"},
        {"地点ID",   "地点",   "575", "470"},
        {"地点名称",  "地点",   "700", "500"},
        {"容量",     "地点",   "785", "400"},
        {"类型",     "地点",   "825", "475"},
        {"报名ID",   "报名记录", "240", "285"},
        {"报名时间",  "报名记录", "230", "355"},
        {"签到状态",  "报名记录", "240", "425"},
        {"签到时间",  "报名记录", "265", "495"},
        {"评价ID",   "评价",   "300", "605"},
        {"评分",     "评价",   "430", "615"},
        {"评价内容",  "评价",   "540", "605"},
    };

    // {旧文本中心x, 旧文本中心y, 实体A, 实体B, 新菱形中心x, 新菱形中心y}
    static final String[][] RELS = {
        {"395", "219", "系别",   "用户",   "255", "72"},
        {"345", "316", "用户",   "角色",   "250", "185"},
        {"185", "604", "角色",   "权限",   "120", "430"},
        {"675", "244", "用户",   "讲座",   "505", "142"},
        {"560", "344", "用户",   "报名记录", "390", "195"},
        {"680", "449", "报名记录", "讲座",   "510", "273"},
        {"920", "294", "讲座",   "讲座分类", "665", "125"},
        {"935", "419", "讲座",   "地点",   "634", "330"},
        {"560", "639", "报名记录", "评价",   "390", "440"},
    };

    // {标签, 旧中心x, 旧中心y, 新中心x, 新中心y}
    static final String[][] CARDS = {
        {"1", "294", "250", "200", "53"},
        {"n", "479", "160", "300", "53"},
        {"m", "468", "194", "335", "150"},
        {"n", "203", "419", "175", "265"},
        {"m", "164", "535", "150", "330"},
        {"n", "129", "659", "150", "600"},
        {"1", "574", "211", "455", "105"},
        {"n", "758", "302", "605", "255"},
        {"1", "617", "170", "405", "140"},
        {"n", "546", "475", "400", "265"},
        {"n", "601", "497", "490", "300"},
        {"1", "841", "420", "735", "310"},
        {"n", "850", "316", "700", "240"},
        {"1", "996", "261", "700", "105"},
        {"n", "873", "377", "645", "285"},
        {"1", "1017", "444", "640", "460"},
        {"1", "574", "585", "405", "510"},
        {"1", "546", "688", "405", "675"},
    };
    static final String DEL_CARD_KEY = "m@500,236";

    static final double DIAMOND_HW = 62, DIAMOND_HH = 27;

    static final String[][] OLD_ENT_RECTS = {
        {"用户",   "507", "114", "106", "42"},
        {"系别",   "168", "279", "104", "42"},
        {"角色",   "82",  "479", "96",  "42"},
        {"权限",   "62",  "689", "96",  "42"},
        {"讲座",   "748", "339", "104", "42"},
        {"讲座分类", "1022", "234", "116", "42"},
        {"地点",   "1030", "469", "100", "42"},
        {"报名记录", "502", "529", "116", "42"},
        {"评价",   "512", "699", "96",  "42"},
    };
    static final String[][] OLD_ATTR_OVALS = {
        {"用户ID", "457", "37"}, {"登录账号", "556", "37"}, {"真实姓名", "416", "77"},
        {"系别ID", "102", "202"}, {"系别名称", "221", "187"}, {"系别描述", "56", "372"},
        {"角色ID", "7", "412"}, {"角色名称", "1", "517"}, {"角色描述", "1", "587"},
        {"权限ID", "7", "642"}, {"权限编码", "1", "752"}, {"权限名称", "116", "752"},
        {"讲座ID", "632", "282"}, {"标题", "770", "250"}, {"讲座时间", "621", "377"},
        {"分类ID", "992", "142"}, {"分类名称", "1076", "97"}, {"层级", "1118", "172"},
        {"地点ID", "1002", "372"}, {"地点名称", "1086", "412"}, {"容量", "998", "537"}, {"类型", "1078", "547"},
        {"报名时间", "376", "602"}, {"报名ID", "652", "527"}, {"签到状态", "706", "587"}, {"签到时间", "646", "662"},
        {"评价ID", "402", "772"}, {"评分", "518", "777"}, {"评价内容", "621", "772"},
    };

    static double oldX(String attr) { for (String[] o : OLD_ATTR_OVALS) if (o[0].equals(attr)) return Double.parseDouble(o[1]); return -9999; }
    static double oldY(String attr) { for (String[] o : OLD_ATTR_OVALS) if (o[0].equals(attr)) return Double.parseDouble(o[2]); return -9999; }
    static double oldEX(String e) { for (String[] o : OLD_ENT_RECTS) if (o[0].equals(e)) return Double.parseDouble(o[1]); return -9999; }
    static double oldEY(String e) { for (String[] o : OLD_ENT_RECTS) if (o[0].equals(e)) return Double.parseDouble(o[2]); return -9999; }
    static double rectW(String e) { for (String[] o : OLD_ENT_RECTS) if (o[0].equals(e)) return Double.parseDouble(o[3]); return 110; }
    static double rectH(String e) { for (String[] o : OLD_ENT_RECTS) if (o[0].equals(e)) return Double.parseDouble(o[4]); return 42; }

    public static void main(String[] args) throws Exception {
        String projectPath = args.length > 0 ? args[0]
                : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            IPackage erPkg = null;
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && "ER图".equals(el.getName())) {
                    erPkg = (IPackage) el;
                    break;
                }
            }
            Object[] dgs = (Object[]) erPkg.getClass().getMethod("getDiagrams").invoke(erPkg);
            IDiagram diag = (IDiagram) dgs[0];
            IPresentation[] all = (IPresentation[]) diag.getClass()
                    .getMethod("getPresentations").invoke(diag);

            // ===== 第一遍：分类收集 =====
            List<INodePresentation> rects = new ArrayList<>();
            List<INodePresentation> ovals = new ArrayList<>();
            List<INodePresentation> texts = new ArrayList<>();
            List<ILinkPresentation> links = new ArrayList<>();
            INodePresentation frame = null;
            for (IPresentation p : all) {
                if (p instanceof INodePresentation) {
                    INodePresentation n = (INodePresentation) p;
                    String t = n.getType();
                    if ("Rectangle".equals(t) && !"Frame".equals(n.getLabel())) rects.add(n);
                    else if ("Oval".equals(t)) ovals.add(n);
                    else if ("Text".equals(t)) texts.add(n);
                    else if ("Frame".equals(t)) frame = n;
                } else if (p instanceof ILinkPresentation) {
                    links.add((ILinkPresentation) p);
                }
            }

            // 实体矩形：包含同名文本
            HashMap<String, INodePresentation> rectByEntity = new HashMap<>();
            for (String[] e : ENTITIES) {
                for (INodePresentation r : rects) {
                    if (rectContainsLabel(r, e[0], texts)) {
                        rectByEntity.put(e[0], r);
                        break;
                    }
                }
            }
            // 属性文本 & 椭圆：文本中心在椭圆内
            HashMap<String, INodePresentation> textByAttr = new HashMap<>();
            HashMap<String, INodePresentation> ovalByAttr = new HashMap<>();
            for (String[] a : ATTRS) {
                for (INodePresentation t : texts) {
                    if (a[0].equals(t.getLabel())) {
                        Point2D c = center(t);
                        for (INodePresentation o : ovals) {
                            if (frame(o).contains(c)) {
                                textByAttr.put(a[0], t);
                                ovalByAttr.put(a[0], o);
                                break;
                            }
                        }
                        break;
                    }
                }
            }
            // 实体名文本：文本中心在实体矩形内
            HashMap<String, INodePresentation> textByEntity = new HashMap<>();
            for (String[] e : ENTITIES) {
                for (INodePresentation t : texts) {
                    if (e[0].equals(t.getLabel())) {
                        Point2D c = center(t);
                        double ox = oldEX(e[0]), oy = oldEY(e[0]);
                        if (c.getX() > ox - 8 && c.getX() < ox + rectW(e[0]) + 8
                                && c.getY() > oy - 8 && c.getY() < oy + rectH(e[0]) + 8) {
                            textByEntity.put(e[0], t);
                            break;
                        }
                    }
                }
            }
            // 关系名文本：标签为关系名且靠近旧中心
            HashMap<String, INodePresentation> relTextByOld = new HashMap<>();
            for (String[] r : RELS) {
                String key = r[0] + "," + r[1];
                double ox = Double.parseDouble(r[0]), oy = Double.parseDouble(r[1]);
                for (INodePresentation t : texts) {
                    if (isRelName(t.getLabel()) && near(center(t), ox, oy, 40)) {
                        relTextByOld.put(key, t);
                        break;
                    }
                }
            }
            // 基数文本
            HashMap<String, INodePresentation> cardByOld = new HashMap<>();
            for (INodePresentation t : texts) {
                String lb = t.getLabel();
                if (lb != null && (lb.equals("1") || lb.equals("n") || lb.equals("m"))) {
                    Point2D c = center(t);
                    cardByOld.put(lb + "@" + (int) c.getX() + "," + (int) c.getY(), t);
                }
            }

            System.out.println("收集: 实体矩形=" + rectByEntity.size() + "/9, 属性椭圆=" + ovalByAttr.size()
                    + "/29, 实体文本=" + textByEntity.size() + "/9, 属性文本=" + textByAttr.size()
                    + "/29, 关系名=" + relTextByOld.size() + "/9, 基数=" + cardByOld.size()
                    + "/19, 连线=" + links.size());

            TransactionManager.beginTransaction();
            Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
            Object editor = factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
            editor.getClass().getMethod("setDiagram", IDiagram.class).invoke(editor, diag);

            // ===== 移动节点 =====
            for (String[] e : ENTITIES) {
                INodePresentation r = rectByEntity.get(e[0]);
                if (r != null) r.setLocation(loc(num(e[1]), num(e[2]), r));
                INodePresentation t = textByEntity.get(e[0]);
                if (t != null) t.setLocation(loc(num(e[1]), num(e[2]), t));
            }
            for (String[] a : ATTRS) {
                INodePresentation o = ovalByAttr.get(a[0]);
                if (o != null) o.setLocation(loc(num(a[2]), num(a[3]), o));
                INodePresentation t = textByAttr.get(a[0]);
                if (t != null) t.setLocation(loc(num(a[2]), num(a[3]), t));
            }
            for (String[] r : RELS) {
                INodePresentation t = relTextByOld.get(r[0] + "," + r[1]);
                if (t != null) t.setLocation(loc(num(r[4]), num(r[5]), t));
            }
            for (String[] c : CARDS) {
                INodePresentation t = cardByOld.get(c[0] + "@" + c[1] + "," + c[2]);
                if (t != null) t.setLocation(loc(num(c[3]), num(c[4]), t));
            }

            // ===== 删除多余 m 标注 =====
            INodePresentation extraM = cardByOld.get(DEL_CARD_KEY);
            if (extraM != null) {
                editor.getClass().getMethod("deletePresentation", IPresentation.class).invoke(editor, extraM);
                System.out.println("删除多余标注 " + DEL_CARD_KEY);
            }

            // ===== 删除全部旧连线 =====
            int dl = 0;
            for (ILinkPresentation l : links) {
                editor.getClass().getMethod("deletePresentation", IPresentation.class).invoke(editor, l);
                dl++;
            }
            System.out.println("删除旧连线 " + dl + " 条");

            // ===== 重建连线 =====
            int created = 0;
            for (String[] a : ATTRS) {
                INodePresentation rect = rectByEntity.get(a[1]);
                INodePresentation oval = ovalByAttr.get(a[0]);
                if (rect == null || oval == null) continue;
                Point2D rc = center(rect), oc = center(oval);
                Point2D p1 = rectBorder(rc, rect.getWidth(), rect.getHeight(), oc);
                Point2D p2 = ovalBorder(oc, oval.getWidth(), oval.getHeight(), rc);
                editor.getClass().getMethod("createLine", Point2D.class, Point2D.class)
                        .invoke(editor, p1, p2);
                created++;
            }
            for (String[] r : RELS) {
                Point2D A = entityCenter(r[2]), B = entityCenter(r[3]);
                Point2D D = new Point2D.Double(num(r[4]), num(r[5]));
                Point2D[] seg = diamondClipped(A, B, D);
                editor.getClass().getMethod("createLine", Point2D.class, Point2D.class)
                        .invoke(editor, seg[0], seg[1]);
                created++;
                Point2D vl = new Point2D.Double(D.getX() - DIAMOND_HW, D.getY());
                Point2D vt = new Point2D.Double(D.getX(), D.getY() - DIAMOND_HH);
                Point2D vr = new Point2D.Double(D.getX() + DIAMOND_HW, D.getY());
                Point2D vb = new Point2D.Double(D.getX(), D.getY() + DIAMOND_HH);
                Point2D[][] edges = {{vl, vt}, {vt, vr}, {vr, vb}, {vb, vl}};
                for (Point2D[] ed : edges) {
                    editor.getClass().getMethod("createLine", Point2D.class, Point2D.class)
                            .invoke(editor, ed[0], ed[1]);
                    created++;
                }
            }
            System.out.println("新建连线 " + created + " 条");

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 紧凑重排完成");

        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    static double num(String s) { return Double.parseDouble(s); }

    static boolean rectContainsLabel(INodePresentation rect, String label, List<INodePresentation> texts) {
        for (INodePresentation t : texts) {
            if (!label.equals(t.getLabel())) continue;
            Point2D c = center(t);
            Point2D p = rect.getLocation();
            if (c.getX() > p.getX() - 5 && c.getX() < p.getX() + rect.getWidth() + 5
                    && c.getY() > p.getY() - 5 && c.getY() < p.getY() + rect.getHeight() + 5) {
                return true;
            }
        }
        return false;
    }

    static boolean isRelName(String lb) {
        return lb.equals("属于") || lb.equals("拥有") || lb.equals("授权") || lb.equals("发布")
                || lb.equals("产生") || lb.equals("对应") || lb.equals("举办于") || lb.equals("生成");
    }

    static java.awt.geom.Rectangle2D frame(INodePresentation n) {
        Point2D p = n.getLocation();
        return new java.awt.geom.Rectangle2D.Double(p.getX() - 3, p.getY() - 3,
                n.getWidth() + 6, n.getHeight() + 6);
    }

    static Point2D center(INodePresentation n) {
        Point2D p = n.getLocation();
        return new Point2D.Double(p.getX() + n.getWidth() / 2, p.getY() + n.getHeight() / 2);
    }

    static Point2D loc(double cx, double cy, INodePresentation n) {
        return new Point2D.Double(cx - n.getWidth() / 2, cy - n.getHeight() / 2);
    }

    static boolean near(Point2D c, double x, double y, double tol) {
        return Math.abs(c.getX() - x) <= tol && Math.abs(c.getY() - y) <= tol;
    }

    static void setFont(INodePresentation t, int size, double w, double h) throws Exception {
        t.setProperty("font.size", String.valueOf(size));
        try { t.setWidth(w); t.setHeight(h); } catch (Throwable ignore) {}
    }

    static Point2D rectBorder(Point2D c, double w, double h, Point2D toward) {
        double dx = toward.getX() - c.getX(), dy = toward.getY() - c.getY();
        double t = Math.min(
                Math.abs(dx) > 1e-9 ? (w / 2) / Math.abs(dx) : 1e9,
                Math.abs(dy) > 1e-9 ? (h / 2) / Math.abs(dy) : 1e9);
        return new Point2D.Double(c.getX() + dx * t, c.getY() + dy * t);
    }

    static Point2D ovalBorder(Point2D c, double w, double h, Point2D toward) {
        double dx = toward.getX() - c.getX(), dy = toward.getY() - c.getY();
        double a = w / 2, b = h / 2;
        double denom = (dx * dx) / (a * a) + (dy * dy) / (b * b);
        double t = denom > 1e-12 ? 1 / Math.sqrt(denom) : 0;
        return new Point2D.Double(c.getX() + dx * t, c.getY() + dy * t);
    }

    static Point2D entityCenter(String name) {
        for (String[] e : ENTITIES) {
            if (e[0].equals(name)) return new Point2D.Double(num(e[1]), num(e[2]));
        }
        return new Point2D.Double();
    }

    /** 线段 A->B 与菱形（中心 D）的相交段 [入口点, 出口点] */
    static Point2D[] diamondClipped(Point2D A, Point2D B, Point2D D) {
        double dx = B.getX() - A.getX(), dy = B.getY() - A.getY();
        Double tFirst = null, tLast = null;
        for (int i = 0; i <= 2000; i++) {
            double t = i / 2000.0;
            double x = A.getX() + dx * t, y = A.getY() + dy * t;
            double f = Math.abs(x - D.getX()) / DIAMOND_HW + Math.abs(y - D.getY()) / DIAMOND_HH;
            if (f <= 1.0) {
                if (tFirst == null) tFirst = t;
                tLast = t;
            }
        }
        if (tFirst == null) return new Point2D[]{A, B};
        return new Point2D[]{
            new Point2D.Double(A.getX() + dx * tFirst, A.getY() + dy * tFirst),
            new Point2D.Double(A.getX() + dx * tLast, A.getY() + dy * tLast)
        };
    }
}
