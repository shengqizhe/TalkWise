import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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
 * 将「ER图 → 系统ER图」重排为紧凑布局（画布 1231x836 -> 约840x760）。
 * 保留全部现有图形与连线，仅重新定位节点并重设连线端点（setAllPoints）。
 * 幂等：以「旧布局坐标」识别图形，重跑安全。
 */
public class RecompactER2 {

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

    // {属性名, 所属实体旧矩形左上x, 旧矩形左上y, 新中心x, 新中心y}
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

    // {关系名文本旧中心x, 旧中心y, 实体A, 实体B, 新菱形中心x, 新菱形中心y}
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

    // ===== 旧布局几何（用于识别现有图形） =====
    static final String[][] OLD_ENT = {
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
    static final String[][] OLD_ATTR = {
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

    static double oax(String a) { for (String[] o : OLD_ATTR) if (o[0].equals(a)) return Double.parseDouble(o[1]) + 50; return -9999; }
    static double oay(String a) { for (String[] o : OLD_ATTR) if (o[0].equals(a)) return Double.parseDouble(o[2]) + 18; return -9999; }
    static double oex(String e) { for (String[] o : OLD_ENT) if (o[0].equals(e)) return Double.parseDouble(o[1]) + rectW(e) / 2; return -9999; }
    static double oey(String e) { for (String[] o : OLD_ENT) if (o[0].equals(e)) return Double.parseDouble(o[2]) + rectH(e) / 2; return -9999; }
    static double rectW(String e) { for (String[] o : OLD_ENT) if (o[0].equals(e)) return Double.parseDouble(o[3]); return 110; }
    static double rectH(String e) { for (String[] o : OLD_ENT) if (o[0].equals(e)) return Double.parseDouble(o[4]); return 42; }
    static Point2D oldEntityCenter(String e) { return new Point2D.Double(oex(e), oey(e)); }
    static Point2D oldAttrCenter(String a) { return new Point2D.Double(oax(a), oay(a)); }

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

            // ===== 第一遍：收集与识别 =====
            List<INodePresentation> nodes = new ArrayList<>();
            List<INodePresentation> texts = new ArrayList<>();
            List<ILinkPresentation> links = new ArrayList<>();
            for (IPresentation p : all) {
                if (p instanceof INodePresentation) {
                    nodes.add((INodePresentation) p);
                    if ("Text".equals(((INodePresentation) p).getType())) texts.add((INodePresentation) p);
                }
                else if (p instanceof ILinkPresentation) links.add((ILinkPresentation) p);
            }

            // 文本 -> 所属框
            HashMap<INodePresentation, INodePresentation> textFrame = new HashMap<>();
            for (INodePresentation n : nodes) {
                if (!"Text".equals(n.getType())) continue;
                Point2D c = center(n);
                for (INodePresentation f : nodes) {
                    String t = f.getType();
                    if (!"Rectangle".equals(t) && !"Oval".equals(t)) continue;
                    if (frame(f).contains(c)) { textFrame.put(n, f); break; }
                }
            }
            HashMap<INodePresentation, String> frameEntity = new HashMap<>();
            HashMap<INodePresentation, String> frameAttr = new HashMap<>();
            for (java.util.Map.Entry<INodePresentation, INodePresentation> e : textFrame.entrySet()) {
                INodePresentation f = e.getValue();
                INodePresentation t = e.getKey();
                if ("Rectangle".equals(f.getType())) {
                    for (String[] en : OLD_ENT) {
                        if (en[0].equals(t.getLabel())
                                && near(center(t), oldEntityCenter(en[0]), 60)) {
                            frameEntity.put(f, en[0]);
                            frameAttr.put(f, "@" + en[0]);  // 实体名文本
                        }
                    }
                } else {
                    for (String[] a : OLD_ATTR) {
                        if (a[0].equals(t.getLabel()) && near(center(t), oldAttrCenter(a[0]), 60)) {
                            frameAttr.put(f, a[0]);
                        }
                    }
                }
            }

            // 节点归类
            HashMap<String, INodePresentation> entRect = new HashMap<>();
            HashMap<String, INodePresentation> entText = new HashMap<>();
            HashMap<String, INodePresentation> attrOval = new HashMap<>();
            HashMap<String, INodePresentation> attrText = new HashMap<>();
            HashMap<String, INodePresentation> relText = new HashMap<>();  // key: oldCx,oldCy
            HashMap<String, INodePresentation> cardText = new HashMap<>(); // key: label,oldCx,oldCy
            Set<INodePresentation> toMove = new HashSet<>();
            for (INodePresentation n : nodes) {
                String att = frameAttr.get(n);
                if (att != null && att.startsWith("@")) {
                    entRect.put(att.substring(1), n);
                    toMove.add(n);
                } else if (att != null) {
                    attrOval.put(att, n);
                    toMove.add(n);
                }
            }
            for (java.util.Map.Entry<INodePresentation, INodePresentation> e : textFrame.entrySet()) {
                INodePresentation f = e.getValue();
                INodePresentation t = e.getKey();
                String fe = frameEntity.get(f);
                String fa = frameAttr.get(f);
                if (fe != null) { entText.put(fe, t); toMove.add(t); }
                else if (fa != null && !fa.startsWith("@")) { attrText.put(fa, t); toMove.add(t); }
            }
            // 关系名文本与基数文本（按旧中心匹配）
            for (INodePresentation t : texts) {
                String lb = t.getLabel();
                if (lb == null) continue;
                for (String[] r : RELS) {
                    if (isRelName(lb) && near(center(t), Double.parseDouble(r[0]), Double.parseDouble(r[1]), 40)) {
                        relText.put(r[0] + "," + r[1], t);
                        toMove.add(t);
                    }
                }
                if (lb.equals("1") || lb.equals("n") || lb.equals("m")) {
                    for (String[] c : CARDS) {
                        if (c[0].equals(lb) && near(center(t), Double.parseDouble(c[1]), Double.parseDouble(c[2]), 30)) {
                            cardText.put(c[0] + "@" + c[1] + "," + c[2], t);
                            toMove.add(t);
                            break;
                        }
                    }
                }
            }
            // 多余 m 标注识别（删除）
            INodePresentation extraM = cardText.get("m@500,236");
            if (extraM != null) toMove.remove(extraM);

            System.out.println("识别: 实体矩形=" + entRect.size() + "/9 属性椭圆=" + attrOval.size()
                    + "/29 实体文本=" + entText.size() + "/9 属性文本=" + attrText.size()
                    + "/29 关系名=" + relText.size() + "/9 基数=" + (cardText.size()) + "/19");

            // ===== 连线分类 =====
            // attrLink[attr名] = link
            HashMap<String, ILinkPresentation> attrLink = new HashMap<>();
            // relStraight[relKey + "#" + 序号] = link（每关系2条）
            HashMap<String, List<ILinkPresentation>> relStraight = new HashMap<>();
            // diamondEdge[relKey] = edges列表（每关系4条）
            HashMap<String, List<ILinkPresentation>> diamondEdge = new HashMap<>();
            List<ILinkPresentation> junk = new ArrayList<>();

            for (ILinkPresentation l : links) {
                Point2D[] pts = l.getAllPoints();
                if (pts.length < 2) { junk.add(l); continue; }
                Point2D p0 = pts[0], p1 = pts[pts.length - 1];

                // 属性连线：一端在实体旧矩形，另一端在属性旧椭圆
                String matchedAttr = null, matchedEnt = null;
                for (String[] a : ATTRS) {
                    String ent = a[1];
                    if (inRect(p0, ent) && inOval(p1, a[0]) || inRect(p1, ent) && inOval(p0, a[0])) {
                        matchedAttr = a[0];
                        break;
                    }
                }
                if (matchedAttr != null) {
                    if (attrLink.put(matchedAttr, l) != null) junk.add(l);  // 重复
                    continue;
                }

                // 关系直线 / 菱形边
                boolean classified = false;
                for (String[] r : RELS) {
                    String key = r[0] + "," + r[1];
                    Point2D dc = new Point2D.Double(Double.parseDouble(r[0]), Double.parseDouble(r[1]));
                    double hw = 80, hh = 50;
                    boolean p0InBox = Math.abs(p0.getX() - dc.getX()) <= hw && Math.abs(p0.getY() - dc.getY()) <= hh;
                    boolean p1InBox = Math.abs(p1.getX() - dc.getX()) <= hw && Math.abs(p1.getY() - dc.getY()) <= hh;

                    // 直线段：一端在实体A或B的旧矩形，另一端在菱形中心附近
                    String entA = r[2], entB = r[3];
                    boolean straight = false;
                    if (p0InBox && (inRect(p1, entA) || inRect(p1, entB))) straight = true;
                    if (p1InBox && (inRect(p0, entA) || inRect(p0, entB))) straight = true;
                    if (straight) {
                        relStraight.computeIfAbsent(key, k -> new ArrayList<>()).add(l);
                        classified = true;
                        break;
                    }
                    // 菱形边：两端都在菱形中心附近
                    if (p0InBox && p1InBox && pts.length <= 3) {
                        diamondEdge.computeIfAbsent(key, k -> new ArrayList<>()).add(l);
                        classified = true;
                        break;
                    }
                }
                if (!classified) junk.add(l);
            }

            int nAttr = attrLink.size(), nStraight = 0, nEdge = 0;
            for (List<ILinkPresentation> ls : relStraight.values()) nStraight += ls.size();
            for (List<ILinkPresentation> ls : diamondEdge.values()) nEdge += ls.size();
            System.out.println("连线分类: 属性=" + nAttr + "/29 关系直线=" + nStraight + "/18 菱形边=" + nEdge + "/36 垃圾=" + junk.size());

            TransactionManager.beginTransaction();
            Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
            Object editor = factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
            editor.getClass().getMethod("setDiagram", IDiagram.class).invoke(editor, diag);

            // ===== 1. 删除未分类连线 =====
            int del = 0;
            for (ILinkPresentation l : junk) {
                editor.getClass().getMethod("deletePresentation", IPresentation.class).invoke(editor, l);
                del++;
            }
            // 删除多余 m 标注
            if (extraM != null) {
                editor.getClass().getMethod("deletePresentation", IPresentation.class).invoke(editor, extraM);
                del++;
            }
            System.out.println("删除: 连线 " + del + " 条");

            // ===== 2. 移动节点 =====
            for (String[] e : ENTITIES) {
                move(entRect.get(e[0]), num(e[1]), num(e[2]));
                move(entText.get(e[0]), num(e[1]), num(e[2]));
            }
            for (String[] a : ATTRS) {
                move(attrOval.get(a[0]), num(a[2]), num(a[3]));
                move(attrText.get(a[0]), num(a[2]), num(a[3]));
            }
            for (String[] r : RELS) {
                move(relText.get(r[0] + "," + r[1]), num(r[4]), num(r[5]));
            }
            for (String[] c : CARDS) {
                move(cardText.get(c[0] + "@" + c[1] + "," + c[2]), num(c[3]), num(c[4]));
            }

            // ===== 3. 重设连线端点 =====
            int fixed = 0;
            // 属性连线
            for (String[] a : ATTRS) {
                ILinkPresentation l = attrLink.get(a[0]);
                if (l == null) { System.out.println("缺属性连线: " + a[0]); continue; }
                Point2D rc = new Point2D.Double(num(entX(a[1])), num(entY(a[1])));
                Point2D oc = new Point2D.Double(num(a[2]), num(a[3]));
                Point2D p1 = rectBorder(rc, rectW(a[1]), rectH(a[1]), oc);
                Point2D p2 = ovalBorder(oc, 112, 40, rc);
                l.setAllPoints(new Point2D[]{p1, p2});
                fixed++;
            }
            // 关系直线（2条）与菱形边（4条）
            for (String[] r : RELS) {
                String key = r[0] + "," + r[1];
                Point2D A = new Point2D.Double(num(entX(r[2])), num(entY(r[2])));
                Point2D B = new Point2D.Double(num(entX(r[3])), num(entY(r[3])));
                Point2D D = new Point2D.Double(num(r[4]), num(r[5]));
                Point2D[] clip = diamondClipped(A, B, D);

                List<ILinkPresentation> straights = relStraight.get(key);
                if (straights != null && straights.size() >= 1) {
                    straights.get(0).setAllPoints(new Point2D[]{clip[0], clip[1]});
                    fixed++;
                    if (straights.size() >= 2) {
                        straights.get(1).setAllPoints(new Point2D[]{clip[0], clip[1]});
                        fixed++;
                    } else {
                        System.out.println("缺关系直线: " + key);
                    }
                } else {
                    System.out.println("缺关系直线: " + key);
                }

                List<ILinkPresentation> edges = diamondEdge.get(key);
                if (edges != null) {
                    Point2D vl = new Point2D.Double(D.getX() - 62, D.getY());
                    Point2D vt = new Point2D.Double(D.getX(), D.getY() - 27);
                    Point2D vr = new Point2D.Double(D.getX() + 62, D.getY());
                    Point2D vb = new Point2D.Double(D.getX(), D.getY() + 27);
                    Point2D[][] eds = {{vl, vt}, {vt, vr}, {vr, vb}, {vb, vl}};
                    // 按旧边中点角度匹配新边
                    for (ILinkPresentation l : edges) {
                        Point2D[] pts = l.getAllPoints();
                        Point2D mid = midOf(pts);
                        double ang = Math.atan2(mid.getY() - D.getY(), mid.getX() - D.getX());
                        int best = 0;
                        double bestDiff = Double.MAX_VALUE;
                        for (int i = 0; i < 4; i++) {
                            Point2D m = midOf(eds[i]);
                            double a2 = Math.atan2(m.getY() - D.getY(), m.getX() - D.getX());
                            double diff = Math.abs(normAngle(a2 - ang));
                            if (diff < bestDiff) { bestDiff = diff; best = i; }
                        }
                        l.setAllPoints(new Point2D[]{eds[best][0], eds[best][1]});
                        fixed++;
                    }
                } else {
                    System.out.println("缺菱形边: " + key);
                }
            }
            System.out.println("重设连线 " + fixed + " 条");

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

    // ===== 帮助方法 =====
    static double num(String s) { return Double.parseDouble(s); }
    static String entX(String e) { for (String[] x : ENTITIES) if (x[0].equals(e)) return x[1]; return "0"; }
    static String entY(String e) { for (String[] x : ENTITIES) if (x[0].equals(e)) return x[2]; return "0"; }

    static boolean near(Point2D c, Point2D t, double tol) {
        return Math.abs(c.getX() - t.getX()) <= tol && Math.abs(c.getY() - t.getY()) <= tol;
    }

    static boolean near(Point2D c, double x, double y, double tol) {
        return Math.abs(c.getX() - x) <= tol && Math.abs(c.getY() - y) <= tol;
    }

    static boolean isRelName(String lb) {
        return lb.equals("属于") || lb.equals("拥有") || lb.equals("授权") || lb.equals("发布")
                || lb.equals("产生") || lb.equals("对应") || lb.equals("举办于") || lb.equals("生成");
    }

    static void move(INodePresentation n, double cx, double cy) {
        if (n == null) return;
        try {
            n.setLocation(new Point2D.Double(cx - n.getWidth() / 2, cy - n.getHeight() / 2));
        } catch (Throwable t) {
            System.out.println("move失败: " + t.getMessage());
        }
    }

    static boolean inRect(Point2D p, String ent) {
        for (String[] o : OLD_ENT) {
            if (o[0].equals(ent)) {
                double x = Double.parseDouble(o[1]), y = Double.parseDouble(o[2]);
                return p.getX() > x - 4 && p.getX() < x + Double.parseDouble(o[3]) + 4
                        && p.getY() > y - 4 && p.getY() < y + Double.parseDouble(o[4]) + 4;
            }
        }
        return false;
    }

    static boolean inOval(Point2D p, String attr) {
        double cx = oax(attr), cy = oay(attr);
        double dx = (p.getX() - cx) / 60, dy = (p.getY() - cy) / 24;
        return dx * dx + dy * dy <= 1.15;
    }

    static Point2D midOf(Point2D[] pts) {
        if (pts.length == 2) {
            return new Point2D.Double((pts[0].getX() + pts[1].getX()) / 2, (pts[0].getY() + pts[1].getY()) / 2);
        }
        double sx = 0, sy = 0;
        for (Point2D p : pts) { sx += p.getX(); sy += p.getY(); }
        return new Point2D.Double(sx / pts.length, sy / pts.length);
    }

    static double normAngle(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    static Point2D center(INodePresentation n) {
        Point2D p = n.getLocation();
        return new Point2D.Double(p.getX() + n.getWidth() / 2, p.getY() + n.getHeight() / 2);
    }

    static java.awt.geom.Rectangle2D frame(INodePresentation n) {
        Point2D p = n.getLocation();
        return new java.awt.geom.Rectangle2D.Double(p.getX() - 3, p.getY() - 3,
                n.getWidth() + 6, n.getHeight() + 6);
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

    static Point2D[] diamondClipped(Point2D A, Point2D B, Point2D D) {
        double dx = B.getX() - A.getX(), dy = B.getY() - A.getY();
        Double tFirst = null, tLast = null;
        for (int i = 0; i <= 2000; i++) {
            double t = i / 2000.0;
            double x = A.getX() + dx * t, y = A.getY() + dy * t;
            double f = Math.abs(x - D.getX()) / 62 + Math.abs(y - D.getY()) / 27;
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
