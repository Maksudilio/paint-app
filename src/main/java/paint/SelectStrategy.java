package paint;

import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;

/**
 * Strategy for selecting drawables on the canvas.
 * Allows users to drag a selection rectangle to select multiple items.
 *
 */
public class SelectStrategy implements ToolStrategy{
    private Point start;
    private Drawable curr = null;

    /**
     * Handle mouse events for selecting drawables. Part of the Strategy pattern.
     * @param e the mouse event
     * @param model the paint model
     */
    @Override
    public void handle(MouseEvent e, PaintModel model) {
        if (e.getEventType().equals(MouseEvent.MOUSE_PRESSED)) {
            start = new Point(e.getX(), e.getY());
            curr = ShapeFactory.create(
                    "Select",
                    start,
                    start,
                    Color.TRANSPARENT,
                    Color.GRAY,
                    1);
            model.setSelect(curr);
        }
        else if (e.getEventType().equals(MouseEvent.MOUSE_DRAGGED)) {
            if(model.getSelect() != null){
                model.updateSelect(new Point(e.getX(), e.getY()));
                model.getSelected().clear();

                for(Drawable d: model.getDrawables()){
                    if (d.intersects((Shape) model.getSelect())) {
                        model.getSelected().add(d);
                    }
                }
            }
            if (curr != null) {
                model.updateDrawablePoint(curr, new Point(e.getX(), e.getY()));
            }
        }
        else if (e.getEventType().equals(MouseEvent.MOUSE_RELEASED)) {
            model.setSelect(null);
            curr = null;
            start = null;
        }
    }
}
