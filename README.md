# Paint

A desktop drawing application written in Java with JavaFX. Draw shapes and freehand lines, fill regions, select and
move what you drew, and undo or redo any action.

## Features

- **Shapes:** circle, oval, rectangle, square, isosceles triangle and right triangle
- **Freehand tools:** squiggle (free drawing) and polyline
- **Bucket fill**, plus fill colour, outline colour and line thickness controls
- **Select and move** drawn objects; **cut, copy, paste and delete**
- **Unlimited undo and redo** for every action
- Menu bar with File (New, Exit) and Edit (Cut, Copy, Paste, Undo, Redo)

## Design

The program follows the **MVC** pattern, with the model and view kept separate, and uses four classic design patterns:

| Pattern | Where it is used |
|---|---|
| **Command** | `DrawCommand`, `MoveCommand`, `DeleteCommand`, `PasteCommand`, `BucketFillCommand` all implement `Command` and are recorded in `CommandHistory`, which gives undo and redo |
| **Strategy** | each drawing tool (`SquiggleStrategy`, `PolylineStrategy`, `MoveStrategy`, `SelectStrategy`, ...) implements `ToolStrategy`, so the canvas handles mouse input without knowing which tool is active |
| **Factory** | `ShapeFactory` creates shapes by name, and `ToolStrategyFactory` creates the matching tool |
| **Observer** | the model notifies the view to repaint when drawing state changes |

```
src/main/java/paint/   application source (model, commands, tool strategies, JavaFX view)
src/test/java/paint/   JUnit tests
```

## Run

Requires JDK 17 or newer and Maven.

```sh
mvn javafx:run
```

## Test

```sh
mvn test
```

The 43 JUnit tests cover the model layer without needing a display:

- command execution, undo and redo, including a randomized sequence of 10,000 undo/redo operations that checks the
  model returns to a consistent state
- clipboard behaviour (cut, copy and paste)
- geometry of every shape (containment, bounds, moving)
- the shape factory

## License

MIT. See [LICENSE](LICENSE).
