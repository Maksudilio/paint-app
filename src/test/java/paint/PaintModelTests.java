package paint;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javafx.scene.paint.Color;
import org.junit.Before;
import org.junit.Test;

/**
 * Tests for the model layer of the Paint application: Command pattern (undo/redo),
 * clipboard, geometry of every shape, and the ShapeFactory.
 * Only needs javafx.scene.paint.Color, so it runs without a display.
 */
public class PaintModelTests {
    private PaintModel model;

    @Before
    public void setUp() {
        model = new PaintModel();
    }

    // ------------------------------------------------------------ helpers
    private static Point p(double x, double y) {
        return new Point(x, y);
    }

    private Shape shape(String type, double x1, double y1, double x2, double y2) {
        return ShapeFactory.create(type, p(x1, y1), p(x2, y2), Color.BURLYWOOD, Color.BLACK, 2.0);
    }

    private Shape draw(String type, double x1, double y1, double x2, double y2) {
        Shape s = shape(type, x1, y1, x2, y2);
        model.getCommandHistory().executeCommand(new DrawCommand(model, s));
        return s;
    }

    private static String describe(Drawable d) {
        StringBuilder sb = new StringBuilder(d.getClass().getSimpleName());
        if (d instanceof Shape s) {
            sb.append(" ").append(s.getStart().x).append(",").append(s.getStart().y)
              .append(" ").append(s.getEnd().x).append(",").append(s.getEnd().y)
              .append(" ").append(s.getFillColour());
            if (d instanceof Triangle t) sb.append(" ").append(t.getThirdVertex().x).append(",").append(t.getThirdVertex().y);
        } else if (d instanceof LineSegment l) {
            for (Point q : l.getPoints()) sb.append(" ").append(q.x).append(",").append(q.y);
        }
        return sb.toString();
    }

    private List<String> snapshot() {
        List<String> out = new ArrayList<>();
        for (Drawable d : model.getDrawables()) out.add(describe(d));
        return out;
    }

    private static final String[] SHAPE_TYPES = {"rectangle", "circle", "oval", "square", "righttriangle", "isoscelestriangle"};

    // ------------------------------------------------------------ CommandHistory
    @Test
    public void drawThenUndoRemovesShape() {
        draw("rectangle", 0, 0, 10, 10);
        assertEquals(1, model.getDrawables().size());
        model.getCommandHistory().undo();
        assertEquals(0, model.getDrawables().size());
    }

    @Test
    public void undoThenRedoRestoresShape() {
        Shape s = draw("circle", 5, 5, 10, 5);
        model.getCommandHistory().undo();
        model.getCommandHistory().redo();
        assertEquals(1, model.getDrawables().size());
        assertSame(s, model.getDrawables().get(0));
    }

    @Test
    public void undoOnEmptyHistoryIsHarmless() {
        model.getCommandHistory().undo();
        model.getCommandHistory().redo();
        assertTrue(model.getDrawables().isEmpty());
    }

    @Test
    public void newCommandClearsRedoStack() {
        draw("rectangle", 0, 0, 5, 5);
        model.getCommandHistory().undo();
        draw("oval", 1, 1, 4, 4);
        model.getCommandHistory().redo(); // nothing to redo now
        assertEquals(1, model.getDrawables().size());
        assertTrue(model.getDrawables().get(0) instanceof Oval);
    }

    @Test
    public void addExecutedCommandDoesNotReExecute() {
        Shape s = shape("rectangle", 0, 0, 10, 10);
        model.addDrawable(s);
        model.getCommandHistory().addExecutedCommand(new MoveCommand(model, new ArrayList<>(List.of(s)), p(0, 0), p(5, 5)));
        assertEquals(0.0, s.getStart().x, 0);
    }

    @Test
    public void undoRedoManyLevelsDeep() {
        for (int i = 0; i < 200; i++) draw("rectangle", i, i, i + 5, i + 5);
        assertEquals(200, model.getDrawables().size());
        for (int i = 0; i < 200; i++) model.getCommandHistory().undo();
        assertEquals(0, model.getDrawables().size());
        for (int i = 0; i < 200; i++) model.getCommandHistory().redo();
        assertEquals(200, model.getDrawables().size());
    }

    @Test
    public void clearHistoryEmptiesBothStacks() {
        draw("rectangle", 0, 0, 5, 5);
        model.getCommandHistory().undo();
        model.getCommandHistory().clear();
        model.getCommandHistory().redo();
        model.getCommandHistory().undo();
        assertTrue(model.getDrawables().isEmpty());
    }

    // ------------------------------------------------------------ individual commands
    @Test
    public void moveCommandMovesAndUndoesEveryShapeType() {
        for (String type : SHAPE_TYPES) {
            PaintModel m = new PaintModel();
            Shape s = shape(type, 10, 20, 40, 60);
            m.addDrawable(s);
            String before = describe(s);
            Command c = new MoveCommand(m, new ArrayList<>(List.of(s)), p(0, 0), p(7, -3));
            m.getCommandHistory().executeCommand(c);
            assertNotEquals(type, before, describe(s));
            m.getCommandHistory().undo();
            assertEquals(type, before, describe(s));
        }
    }

    @Test
    public void moveCommandMovesSquiggle() {
        Squiggle sq = new Squiggle(p(0, 0), p(1, 1), Color.BLACK);
        sq.addPoint(p(2, 5));
        model.addDrawable(sq);
        model.getCommandHistory().executeCommand(new MoveCommand(model, new ArrayList<>(List.of(sq)), p(0, 0), p(10, 10)));
        assertEquals(10.0, sq.getPoints().get(0).x, 0);
        assertEquals(15.0, sq.getPoints().get(2).y, 0);
        model.getCommandHistory().undo();
        assertEquals(0.0, sq.getPoints().get(0).x, 0);
    }

    @Test
    public void deleteCommandRemovesSelectionAndUndoRestoresOrder() {
        Shape a = draw("rectangle", 0, 0, 1, 1), b = draw("oval", 2, 2, 3, 3), c = draw("circle", 4, 4, 5, 5),
                d = draw("square", 6, 6, 7, 7);
        List<String> before = snapshot();
        model.getSelected().addAll(List.of(b, d));
        model.getCommandHistory().executeCommand(new DeleteCommand(model, new ArrayList<>(model.getSelected())));
        assertEquals(List.of(a, c), model.getDrawables());
        assertTrue(model.getSelected().isEmpty());
        model.getCommandHistory().undo();
        assertEquals(before, snapshot());
        assertSame(b, model.getDrawables().get(1));
        assertSame(d, model.getDrawables().get(3));
    }

    @Test
    public void bucketFillChangesColourAndUndoRestoresIt() {
        Shape s = draw("rectangle", 0, 0, 10, 10);
        Color old = s.getFillColour();
        model.getCommandHistory().executeCommand(new BucketFillCommand(model, s, Color.RED));
        assertEquals(Color.RED, s.getFillColour());
        model.getCommandHistory().undo();
        assertEquals(old, s.getFillColour());
        model.getCommandHistory().redo();
        assertEquals(Color.RED, s.getFillColour());
    }

    // ------------------------------------------------------------ clipboard
    @Test
    public void copySelectedOnly() {
        Shape a = draw("rectangle", 0, 0, 1, 1);
        draw("oval", 2, 2, 3, 3);
        model.getSelected().add(a);
        model.copy();
        assertEquals(1, model.getClipboard().size());
        assertSame(a, model.getClipboard().get(0));
    }

    @Test
    public void copyWithNoSelectionCopiesEverything() {
        draw("rectangle", 0, 0, 1, 1);
        draw("oval", 2, 2, 3, 3);
        model.copy();
        assertEquals(2, model.getClipboard().size());
    }

    @Test
    public void pasteCreatesIndependentDeepCopies() {
        Shape a = draw("rectangle", 0, 0, 10, 10);
        model.getSelected().add(a);
        model.copy();
        model.getCommandHistory().executeCommand(new PasteCommand(model));
        assertEquals(2, model.getDrawables().size());
        Shape pasted = (Shape) model.getDrawables().get(1);
        assertNotSame(a, pasted);
        pasted.move(100, 100);
        assertEquals(0.0, a.getStart().x, 0); // original untouched
        assertEquals(1, model.getSelected().size());
        assertSame(pasted, model.getSelected().get(0));
    }

    @Test
    public void pasteUndoRemovesOnlyPastedItems() {
        Shape a = draw("rectangle", 0, 0, 10, 10);
        model.getSelected().add(a);
        model.copy();
        model.getCommandHistory().executeCommand(new PasteCommand(model));
        model.getCommandHistory().undo();
        assertEquals(List.of(a), model.getDrawables());
    }

    @Test
    public void copyOfEachDrawableTypeIsDeep() {
        List<Drawable> all = new ArrayList<>();
        for (String t : SHAPE_TYPES) all.add(shape(t, 1, 2, 30, 40));
        Squiggle sq = new Squiggle(p(0, 0), p(5, 5), Color.BLACK);
        sq.addPoint(p(9, 1));
        all.add(sq);
        Polyline pl = new Polyline(p(0, 0), p(3, 3), Color.BLACK);
        all.add(pl);
        for (Drawable d : all) {
            String before = describe(d);
            Drawable copy = d.copy();
            assertEquals(d.getClass(), copy.getClass());
            assertEquals(before, describe(copy));
            copy.move(50, 50);
            assertEquals("original changed after moving copy: " + d.getClass(), before, describe(d));
        }
    }

    // ------------------------------------------------------------ randomised undo/redo invariant
    @Test
    public void randomisedOperationsAlwaysMatchHistoryModel() {
        int ops = 0;
        for (long seed = 1; seed <= 100; seed++) {
            Random rnd = new Random(seed);
            PaintModel m = new PaintModel();
            List<List<String>> states = new ArrayList<>();
            states.add(new ArrayList<>());
            int idx = 0;
            for (int step = 0; step < 100; step++) {
                int op = rnd.nextInt(7);
                boolean pushed = false;
                switch (op) {
                    case 0, 1 -> { // draw
                        Shape s = ShapeFactory.create(SHAPE_TYPES[rnd.nextInt(SHAPE_TYPES.length)],
                                p(rnd.nextInt(500), rnd.nextInt(500)), p(rnd.nextInt(500), rnd.nextInt(500)),
                                Color.BURLYWOOD, Color.BLACK, 2.0);
                        m.getCommandHistory().executeCommand(new DrawCommand(m, s));
                        pushed = true;
                    }
                    case 2 -> { // move a random subset (kept in drawable order, as SelectStrategy does)
                        if (!m.getDrawables().isEmpty()) {
                            ArrayList<Drawable> sel = new ArrayList<>();
                            for (Drawable d : m.getDrawables()) if (rnd.nextBoolean()) sel.add(d);
                            if (!sel.isEmpty()) {
                                m.getCommandHistory().executeCommand(new MoveCommand(m, sel, p(0, 0), p(rnd.nextInt(50) + 1, rnd.nextInt(50) + 1)));
                                pushed = true;
                            }
                        }
                    }
                    case 3 -> { // delete a random subset
                        ArrayList<Drawable> sel = new ArrayList<>();
                        for (Drawable d : m.getDrawables()) if (rnd.nextInt(3) == 0) sel.add(d);
                        if (!sel.isEmpty()) {
                            m.getCommandHistory().executeCommand(new DeleteCommand(m, sel));
                            pushed = true;
                        }
                    }
                    case 4 -> { // bucket fill
                        List<Shape> shapes = new ArrayList<>();
                        for (Drawable d : m.getDrawables()) if (d instanceof Shape s) shapes.add(s);
                        if (!shapes.isEmpty()) {
                            m.getCommandHistory().executeCommand(new BucketFillCommand(m, shapes.get(rnd.nextInt(shapes.size())),
                                    new Color(rnd.nextDouble(), rnd.nextDouble(), rnd.nextDouble(), 1)));
                            pushed = true;
                        }
                    }
                    case 5 -> {
                        m.getCommandHistory().undo();
                        if (idx > 0) idx--;
                    }
                    default -> {
                        m.getCommandHistory().redo();
                        if (idx < states.size() - 1) idx++;
                    }
                }
                if (pushed) {
                    List<String> snap = new ArrayList<>();
                    for (Drawable d : m.getDrawables()) snap.add(describe(d));
                    while (states.size() > idx + 1) states.remove(states.size() - 1);
                    states.add(snap);
                    idx++;
                }
                List<String> actual = new ArrayList<>();
                for (Drawable d : m.getDrawables()) actual.add(describe(d));
                assertEquals("seed " + seed + " step " + step + " op " + op, states.get(idx), actual);
                ops++;
            }
        }
        assertEquals(10_000, ops);
    }

    // ------------------------------------------------------------ rectangle / square
    @Test
    public void rectangleNormalisesCornersForAnyDragDirection() {
        double[][] ends = {{10, 10}, {-10, 10}, {10, -10}, {-10, -10}};
        for (double[] e : ends) {
            Rectangle r = (Rectangle) shape("rectangle", 0, 0, e[0], e[1]);
            assertEquals(10, r.getWidth(), 0);
            assertEquals(10, r.getHeight(), 0);
            assertEquals(Math.min(0, e[0]), r.getLeftCornerX(), 0);
            assertEquals(Math.min(0, e[1]), r.getLeftCornerY(), 0);
        }
    }

    @Test
    public void rectangleContainsInsideEdgeOutside() {
        Rectangle r = (Rectangle) shape("rectangle", 10, 10, 50, 40);
        assertTrue(r.contains(p(30, 25)));
        assertTrue(r.contains(p(10, 10)));
        assertTrue(r.contains(p(50, 40)));
        assertFalse(r.contains(p(9.99, 25)));
        assertFalse(r.contains(p(30, 40.01)));
    }

    @Test
    public void rectangleIntersectsMatchesReferenceOnRandomPairs() {
        Random rnd = new Random(7);
        for (int i = 0; i < 20_000; i++) {
            double ax = rnd.nextInt(100), ay = rnd.nextInt(100), bx = rnd.nextInt(100), by = rnd.nextInt(100);
            double cx = rnd.nextInt(100), cy = rnd.nextInt(100), dx = rnd.nextInt(100), dy = rnd.nextInt(100);
            Rectangle r1 = (Rectangle) shape("rectangle", ax, ay, bx, by);
            Rectangle r2 = (Rectangle) shape("rectangle", cx, cy, dx, dy);
            boolean expect = Math.min(ax, bx) < Math.max(cx, dx) && Math.max(ax, bx) > Math.min(cx, dx)
                    && Math.min(ay, by) < Math.max(cy, dy) && Math.max(ay, by) > Math.min(cy, dy);
            assertEquals(expect, r1.intersects(r2));
        }
    }

    @Test
    public void squareAlwaysHasEqualSidesInEveryQuadrant() {
        Random rnd = new Random(11);
        for (int i = 0; i < 20_000; i++) {
            Square s = (Square) shape("square", 100, 100, 100 + rnd.nextInt(401) - 200, 100 + rnd.nextInt(401) - 200);
            assertEquals(s.getWidth(), s.getHeight(), 1e-9);
        }
    }

    @Test
    public void squareFollowsDragWhenEndPointChanges() {
        Square s = (Square) shape("square", 0, 0, 5, 5);
        s.setEndPoint(p(-30, 12));
        assertEquals(30, s.getWidth(), 0);
        assertEquals(30, s.getHeight(), 0);
        assertEquals(-30, s.getLeftCornerX(), 0);
    }

    // ------------------------------------------------------------ oval / circle
    @Test
    public void ovalContainsUsesEllipseEquation() {
        Oval o = (Oval) shape("oval", 100, 100, 120, 110); // rx=20 ry=10
        assertTrue(o.contains(p(100, 100)));
        assertTrue(o.contains(p(119, 100)));
        assertTrue(o.contains(p(100, 109)));
        assertFalse(o.contains(p(121, 100)));
        assertFalse(o.contains(p(100, 111)));
        assertFalse(o.contains(p(118, 108))); // inside bounding box, outside the ellipse
    }

    @Test
    public void degenerateOvalContainsNothing() {
        Oval o = (Oval) shape("oval", 5, 5, 5, 5);
        assertFalse(o.contains(p(5, 5)));
    }

    @Test
    public void circleRadiusIsDistanceFromCentreToEndPoint() {
        Circle c = (Circle) shape("circle", 0, 0, 3, 4);
        assertEquals(10, c.getWidth(), 1e-9);
        assertEquals(10, c.getHeight(), 1e-9);
        assertTrue(c.contains(p(4.9, 0)));
        assertFalse(c.contains(p(5.1, 0)));
    }

    @Test
    public void circleContainsAgreesWithDistanceOnRandomPoints() {
        Random rnd = new Random(3);
        Circle c = (Circle) shape("circle", 200, 200, 260, 200); // radius 60
        for (int i = 0; i < 50_000; i++) {
            double x = rnd.nextDouble() * 400, y = rnd.nextDouble() * 400;
            assertEquals(Math.hypot(x - 200, y - 200) <= 60, c.contains(p(x, y)));
        }
    }

    @Test
    public void ovalIntersectsRectangle() {
        Oval o = (Oval) shape("oval", 100, 100, 120, 110);
        assertTrue(o.intersects((Rectangle) shape("rectangle", 90, 90, 110, 110)));
        assertTrue(o.intersects((Rectangle) shape("rectangle", 118, 95, 150, 105)));
        assertFalse(o.intersects((Rectangle) shape("rectangle", 125, 95, 150, 105)));
        assertFalse(o.intersects((Rectangle) shape("rectangle", 118, 109.5, 119, 130))); // corner of the box, outside the ellipse
    }

    // ------------------------------------------------------------ triangles
    @Test
    public void rightTriangleThirdVertexSharesXWithStartAndYWithEnd() {
        RightTriangle t = (RightTriangle) shape("righttriangle", 10, 10, 50, 40);
        assertEquals(10, t.getThirdVertex().x, 0);
        assertEquals(40, t.getThirdVertex().y, 0);
    }

    @Test
    public void isoscelesThirdVertexMirrorsEndPointAcrossStartX() {
        IsoscelesTriangle t = (IsoscelesTriangle) shape("isoscelestriangle", 100, 10, 130, 50);
        assertEquals(70, t.getThirdVertex().x, 0);
        assertEquals(50, t.getThirdVertex().y, 0);
        double dEnd = Math.hypot(130 - 100, 50 - 10), dThird = Math.hypot(70 - 100, 50 - 10);
        assertEquals(dEnd, dThird, 1e-9);
    }

    @Test
    public void triangleThirdVertexFollowsEndPoint() {
        IsoscelesTriangle t = (IsoscelesTriangle) shape("isoscelestriangle", 100, 10, 130, 50);
        t.setEndPoint(p(160, 90));
        assertEquals(40, t.getThirdVertex().x, 0);
        assertEquals(90, t.getThirdVertex().y, 0);
    }

    private static double cross(Point a, Point b, Point c) {
        return (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
    }

    @Test
    public void triangleContainsAgreesWithCrossProductTestOnRandomPoints() {
        Random rnd = new Random(5);
        int checked = 0;
        for (String type : new String[]{"righttriangle", "isoscelestriangle"}) {
            for (int k = 0; k < 20; k++) {
                Triangle t = (Triangle) shape(type, 150 + rnd.nextInt(50), 50 + rnd.nextInt(50), 20 + rnd.nextInt(300), 200 + rnd.nextInt(150));
                Point a = t.getStart(), b = t.getEnd(), c = t.getThirdVertex();
                for (int i = 0; i < 2_500; i++) {
                    Point q = p(rnd.nextDouble() * 400, rnd.nextDouble() * 400);
                    double d1 = cross(a, b, q), d2 = cross(b, c, q), d3 = cross(c, a, q);
                    boolean expect = !((d1 < 0 || d2 < 0 || d3 < 0) && (d1 > 0 || d2 > 0 || d3 > 0));
                    assertEquals(expect, t.contains(q));
                    checked++;
                }
            }
        }
        assertEquals(100_000, checked);
    }

    @Test
    public void triangleIntersectsRectangleCases() {
        Triangle t = (Triangle) shape("righttriangle", 0, 0, 100, 100); // vertices (0,0) (100,100) (0,100)
        assertTrue(t.intersects((Rectangle) shape("rectangle", 10, 60, 20, 70)));   // rectangle fully inside
        assertTrue(t.intersects((Rectangle) shape("rectangle", -50, -50, 5, 5)));   // contains a vertex
        assertTrue(t.intersects((Rectangle) shape("rectangle", -10, 49, 60, 51)));   // spans the triangle: no vertex of either inside the other, edges cross
        assertFalse(t.intersects((Rectangle) shape("rectangle", 200, 200, 250, 250)));
        assertFalse(t.intersects((Rectangle) shape("rectangle", 60, 0, 90, 20)));   // above the hypotenuse
    }

    @Test
    public void triangleMoveShiftsAllThreeVertices() {
        Triangle t = (Triangle) shape("isoscelestriangle", 100, 10, 130, 50);
        t.move(5, -5);
        assertEquals(105, t.getStart().x, 0);
        assertEquals(135, t.getEnd().x, 0);
        assertEquals(75, t.getThirdVertex().x, 0);
        assertEquals(45, t.getThirdVertex().y, 0);
    }

    // ------------------------------------------------------------ line segments
    @Test
    public void squiggleSelectionByRectangle() {
        Squiggle sq = new Squiggle(p(0, 0), p(100, 100), Color.BLACK);
        assertTrue(sq.intersects((Rectangle) shape("rectangle", 40, 40, 60, 60)));    // passes through, no vertex inside
        assertTrue(sq.intersects((Rectangle) shape("rectangle", -5, -5, 5, 5)));      // vertex inside
        assertFalse(sq.intersects((Rectangle) shape("rectangle", 60, 0, 90, 20)));    // beside the line
    }

    @Test
    public void polylineSegmentsAllCountForIntersection() {
        Polyline pl = new Polyline(p(0, 0), p(50, 0), Color.BLACK);
        pl.addPoint(p(50, 80));
        assertTrue(pl.intersects((Rectangle) shape("rectangle", 45, 30, 55, 40)));
        assertFalse(pl.intersects((Rectangle) shape("rectangle", 10, 30, 40, 40)));
    }

    @Test
    public void lineSegmentIgnoresDuplicateEndPointAndRejectsBadStrokeWidth() {
        Squiggle sq = new Squiggle(p(3, 3), p(3, 3), Color.BLACK);
        assertEquals(1, sq.getPoints().size());
        sq.setStrokeWidth(-4);
        assertEquals(2.0, sq.strokeWidth, 0);
    }

    // ------------------------------------------------------------ opacity
    @Test
    public void opacityScalesAndRestoresWithoutLeavingColourRange() {
        Shape s = shape("rectangle", 0, 0, 10, 10);
        s.setOpacity(0.25, 0.5);
        assertEquals(0.25, s.getFillColour().getOpacity(), 1e-9);
        s.setOpacity(4, 2); // the drag-end restore used by the tools
        assertEquals(1.0, s.getFillColour().getOpacity(), 1e-9);
    }

    // ------------------------------------------------------------ factory and model
    @Test
    public void factoryBuildsEverySupportedType() {
        String[] names = {"Rectangle", "Circle", "Oval", "Square", "RightTriangle", "IsoscelesTriangle", "Select"};
        Class<?>[] cls = {Rectangle.class, Circle.class, Oval.class, Square.class, RightTriangle.class, IsoscelesTriangle.class, Rectangle.class};
        for (int i = 0; i < names.length; i++) {
            Shape s = ShapeFactory.create(names[i], p(0, 0), p(10, 10), Color.RED, Color.BLACK, 3.0);
            assertEquals(cls[i], s.getClass());
            assertEquals(3.0, s.getStrokeWidth(), 0);
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void factoryRejectsUnknownType() {
        ShapeFactory.create("hexagon", p(0, 0), p(1, 1), Color.RED, Color.BLACK, 1);
    }

    @Test
    public void modelNotifiesObserversOnChange() {
        int[] calls = {0};
        model.addObserver((o, arg) -> calls[0]++);
        draw("rectangle", 0, 0, 5, 5);
        model.getCommandHistory().undo();
        model.setStrokeWidth(4);
        assertTrue("expected at least 3 notifications, got " + calls[0], calls[0] >= 3);
    }

    @Test
    public void modelRejectsNonPositiveStrokeWidth() {
        model.setStrokeWidth(5);
        model.setStrokeWidth(0);
        model.setStrokeWidth(-1);
        assertEquals(5.0, model.getStrokeWidth(), 0);
    }

    @Test
    public void modelIgnoresNullDrawable() {
        model.addDrawable(null);
        assertTrue(model.getDrawables().isEmpty());
    }

    @Test
    public void updateDrawablePointOnlyAffectsKnownDrawables() {
        Shape known = draw("rectangle", 0, 0, 5, 5);
        Shape stranger = shape("rectangle", 0, 0, 5, 5);
        model.updateDrawablePoint(known, p(9, 9));
        model.updateDrawablePoint(stranger, p(9, 9));
        assertEquals(9, known.getEnd().x, 0);
        assertEquals(5, stranger.getEnd().x, 0);
    }
}
