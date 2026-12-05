package com.whitewoodcity.control;

import module java.base;
import module javafx.controls;
import com.almasb.fxgl.dsl.FXGL;
import com.google.common.collect.BiMap;
import com.whitewoodcity.fxcityeditor.EditorApp;
import com.whitewoodcity.fxcityeditor.GameApp;
import com.whitewoodcity.fxgl.texture.TransitTexture;
import com.whitewoodcity.javafx.binding.XBindings;
import com.whitewoodcity.node.EditableRectangle;
import com.whitewoodcity.node.KeyFrame;
import com.whitewoodcity.node.NumberField;
import io.javafx.whitewoodcity.jvg.JVG;
import io.javafx.whitewoodcity.transition.RotateJsonKeys;
import io.javafx.whitewoodcity.transition.Rotates;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import javafx.scene.control.Label;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import static com.whitewoodcity.control.MainMenu.DELETE_BUTTON_PREFIX;

public class BottomPane extends Pane {
  public final List<KeyFrame> keyFrames = new ArrayList<>();
  public KeyFrame currentFrame;

  private final List<Transition> transitions = new ArrayList<>();

  public NumberField totalTime = new NumberField(100);
  public Line line;

  public BottomPane() {
    this.setPrefHeight(300);
    totalTime.setText("1");

    keyFrames.add(new KeyFrame(20, 50).setTime(new Duration(0)).setColor(Color.ORANGE));
    currentFrame = keyFrames.getFirst();

    var hbox = new HBox(20);
    hbox.setAlignment(Pos.TOP_RIGHT);
    hbox.setPadding(new Insets(20));
    var jvgButton = new Button("JVG data");
    var objectButton = new Button("{ Frame Data }");
    var arrayButton = new Button("[ Transit Data ]");
    var loopButton = new Button("↻");
    var playButton = new Button("▶");
    var pauseButton = new Button("⏸");
    var stopButton = new Button("⏹");
    var addButton = new Button("+");

    hbox.layoutXProperty().bind(this.widthProperty().subtract(hbox.widthProperty()));
    hbox.getChildren().addAll(loopButton, playButton, pauseButton, stopButton, new Label("Total Time: "), totalTime, addButton, jvgButton, objectButton, arrayButton);

    line = new Line();
    line.setStroke(Color.DARKCYAN);
    line.setStrokeWidth(10);
    line.setStrokeLineCap(StrokeLineCap.ROUND);
    line.startXProperty().bind(widthProperty().map(w -> w.doubleValue() / 5));
    line.startYProperty().bind(hbox.layoutYProperty().add(hbox.heightProperty().multiply(2)));
    line.endXProperty().bind(widthProperty().map(w -> w.doubleValue() * 4 / 5));
    line.endYProperty().bind(line.startYProperty());

    var anchor = new Line();
    anchor.setStrokeLineCap(StrokeLineCap.ROUND);
    anchor.setStrokeWidth(20);
    anchor.setStroke(Color.LIGHTBLUE);
    anchor.endXProperty().bind(anchor.startXProperty());
    anchor.startXProperty().bind(line.startXProperty());
    anchor.startYProperty().bind(line.startYProperty().subtract(25));
    anchor.endYProperty().bind(anchor.startYProperty().add(50));

    this.getChildren().addAll(hbox, line, anchor);

    bindKeyFrameTag(currentFrame, line, false);
    var timeField = buildTimeFieldForKeyFrame(currentFrame, false);
    getChildren().addAll(currentFrame, timeField);

    addButton.setOnAction(_ -> buildKeyFrame(totalTime.getDouble() * 1000));

    jvgButton.setOnAction(_ -> showJVGData());
    objectButton.setOnAction(_ -> showFrameData());
    arrayButton.setOnAction(_ -> showTransitData());

    playButton.setOnAction(_ -> playTransition());
    loopButton.setOnAction(_ -> playTransition(Timeline.INDEFINITE));

    stopButton.setOnAction(_ -> select(currentFrame));
  }

  public void buildKeyFrame(double timeInMillis) {
    keyFrames.sort(Comparator.comparingDouble(KeyFrame::getTimeInSeconds));
    var kf = addKeyFrame(timeInMillis);

    bindKeyFrameTag(kf, line, true);
    var tf = buildTimeFieldForKeyFrame(kf, true);
    var delButton = buildDelButtonForKeyFrame(kf, tf);
    getChildren().addAll(kf, tf, delButton);

    select(kf);
  }

  private void playTransition() {
    playTransition(1);
  }

  public void clearTransition(){
    transitions.forEach(Animation::stop);
    transitions.clear();
  }

  private void playTransition(int cycleCount) {
    var jsonArray = buildTransitionJson();
    var app = FXGL.<GameApp>getAppCast();
    app.clear();
    var items = EditorApp.getEditorApp().leftColumn.getTreeItems();
    for (int i = items.size() - 1; i >= 0; i--) {
      var item = items.get(i);
      var originalRect = keyFrames.getFirst().getRectBiMap().get(item);
      var rect = originalRect.deepClone();
      rect.update();
      var node = rect.getNode();
      if (node instanceof JVG jvg) {
        var o = jvg.getOpacity();
        jvg.setOpacity(1);
        node = jvg.toImageView();
        jvg.setOpacity(o);
      }
      var json = jsonArray.getJsonArray(i);
      app.entity.getViewComponent().addChild(node);
      var rotates = new Rotates(node);
      var tran = rotates.buildTransition("", json.toString());
      tran.setCycleCount(cycleCount);
      transitions.add(tran);
    }
    transitions.forEach(Animation::play);
  }

  public KeyFrame addKeyFrame(double timeInMillis) {
    var kf = generateKeyFrame(Duration.millis(timeInMillis));

    kf.copyFrom(currentFrame);
    keyFrames.add(kf);

    return kf;
  }

  KeyFrame generateKeyFrame(Duration duration) {
    return new KeyFrame(20, 50).setTime(duration).setColor(Color.ORANGE);//LIGHTSEAGREEN
  }

  private void select(KeyFrame keyFrame) {
    keyFrames.forEach(KeyFrame::deSelect);
    keyFrame.select();
    currentFrame = keyFrame;
    FXGL.<GameApp>getAppCast().update();
  }

  private void bindKeyFrameTag(KeyFrame kf, Line line, boolean draggable) {
    var ox = kf.getX();

    kf.bindCenterX(XBindings.reduceDoubleValue(kf.timeProperty().map(Duration::toSeconds), totalTime.valueProperty().map(t -> Math.max(t.doubleValue(), 0.0001)),
      line.startXProperty(), line.endXProperty(),
      (keyFrameTime, totalTime, startX, endX) -> Math.min(startX + (endX - startX) * keyFrameTime / totalTime, endX)));
    kf.bindCenterY(line.startYProperty());

    kf.setOnMousePressed(_ -> select(kf));

    if (draggable) {
      kf.setOnMouseDragged(e -> {
        var cx = e.getX() - ox;
        var ex = ox + cx - line.getStartX();

        ex = Math.clamp(ex, 0, line.getEndX() - line.getStartX());

        kf.setTime(Duration.seconds(ex * totalTime.getDouble() / (line.getEndX() - line.getStartX())));
      });
    }
  }

  private Button buildDelButtonForKeyFrame(KeyFrame kf, TextField timeField) {
    var delButton = new Button("×");
    delButton.translateXProperty().bind(kf.xProperty());
    delButton.translateYProperty().bind(kf.yProperty().add(kf.heightProperty()).add(timeField.heightProperty()));
    var gameApp = FXGL.<GameApp>getAppCast();
    delButton.setOnAction(_ -> {
      keyFrames.remove(kf);
      getChildren().removeAll(kf, timeField, delButton);
      select(keyFrames.getLast());
    });
    delButton.setId(DELETE_BUTTON_PREFIX + Math.random());
    return delButton;
  }

  public EditableRectangle delete(TreeItem<Node> item) {
    var rect = currentFrame.getRectBiMap().get(item);

    if (rect.parent() != null) {
      EditorApp.getEditorApp().bottomPane.setParent(item, null);
    }
    if (!rect.children().isEmpty()) {
      new ArrayList<>(rect.children()).forEach(child -> {
        var i = currentFrame.getRectBiMap().inverse().get(child);
        EditorApp.getEditorApp().bottomPane.setParent(i, null);
      });
    }

    keyFrames.forEach(f -> {
      var m = f.getRectBiMap();
      m.remove(item);
    });

    return rect;
  }

  public void setParent(TreeItem<Node> child, TreeItem<Node> parent) {
    keyFrames.forEach(f -> {
      var m = f.getRectBiMap();
      var c = m.get(child);
      var p = m.get(parent);
      if (c != null) c.setParent(p);
    });
  }

  private TextField buildTimeFieldForKeyFrame(KeyFrame kf, boolean editable) {
    var timeField = new NumberField(0, (int) totalTime.getDouble() + 1);
    timeField.translateXProperty().bind(kf.xProperty());
    timeField.translateYProperty().bind(kf.yProperty().add(kf.heightProperty()));
    timeField.setPrefWidth(kf.getWidth() * 2);
    timeField.textProperty().bind(kf.timeProperty().map(t -> t.toSeconds() + ""));
    if (editable) {
      Runnable onFocusAction = () -> {
        timeField.textProperty().unbind();
        timeField.setEditable(true);
        timeField.setMaxValue(totalTime.getDouble());
      };
      Runnable lostFocusAction = () -> {
        timeField.textProperty().unbind();
        kf.setTime(Duration.seconds(timeField.getDouble()));
        timeField.textProperty().bind(kf.timeProperty().map(t -> t.toSeconds() + ""));
        timeField.setEditable(false);
      };
      timeField.setOnMouseClicked(_ -> onFocusAction.run());
      timeField.setOnKeyPressed(e -> {
        if (e.getCode() == KeyCode.ENTER) {
          lostFocusAction.run();
        }
      });
      timeField.focusedProperty().addListener((_, _, newValue) -> {
        if (newValue)
          onFocusAction.run();
        else
          lostFocusAction.run();
      });
    } else {
      timeField.setDisable(true);
    }
    return timeField;
  }

  JsonObject extractJsonFromNode(Node node) {
    var json = new JsonObject();

    switch (node) {
      case EditableRectangle rect -> {
        return extractJsonFromNode(rect.getNode());
      }
      case JVG jvg -> {
        var xy = jvg.getXY();
        json.put(RotateJsonKeys.X.key(), xy.getX());
        json.put(RotateJsonKeys.Y.key(), xy.getY());
        json.put(RotateJsonKeys.OPACITY.key(),jvg.getOpacity());
      }
      case ImageView imageView -> {
        json.put(RotateJsonKeys.X.key(), imageView.getX());
        json.put(RotateJsonKeys.Y.key(), imageView.getY());
        json.put(RotateJsonKeys.OPACITY.key(), imageView.getOpacity());
      }
      default -> {
      }
    }
    var rotates = new JsonArray();
    for (var rotateRaw : node.getTransforms()) {
      var rotate = (Rotate) rotateRaw;
      var rjson = new JsonObject();
      rjson.put(RotateJsonKeys.PIVOT_X.key(), rotate.getPivotX());
      rjson.put(RotateJsonKeys.PIVOT_Y.key(), rotate.getPivotY());
      rjson.put(RotateJsonKeys.ANGLE.key(), rotate.getAngle());
      rotates.add(rjson);
    }
    json.put(RotateJsonKeys.ROTATES.key(), rotates);
    return json;
  }

  private void showJVGData() {
    ButtonType okButtonType = ButtonType.OK;
    Dialog<ButtonType> dialog = new Dialog<>();

    var vbox = new VBox();
//    var kf = currentFrame;
    var map = currentFrame.getRectBiMap();
    vbox.setSpacing(5);

    var save = createSaveButton(map, dialog);
    vbox.getChildren().add(save);

    vbox.getChildren().add(new Separator());

    var textarea = new TextArea();
    textarea.setWrapText(true);
    textarea.setEditable(false);
    textarea.setPrefHeight(100);
    var components = "";
    var text = "";
    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var rect = map.get(item);
      if (rect.getNode() instanceof JVG jvg) {
        var fileName= EditorApp.getEditorApp().leftColumn.getText(item);
        var compName = fileName.replaceAll("\\.jvg$", "").toUpperCase();
        text += compName + "(\"" + fileName +"\"," + jvg.getTransforms().size()+ "),\n\r";
        components = compName + (components.isBlank()?"":",") + components;
      }
    }
    textarea.setText(components + "\n\r\n\r"+ text);

    vbox.getChildren().addAll(textarea,new Separator());

    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var rect = map.get(item);
      if (rect.getNode() instanceof JVG jvg) {
        var textArea = new TextArea(jvg.toJsonString());
        textArea.wrapTextProperty().bind(textarea.wrapTextProperty());
        textArea.editableProperty().bind(textarea.editableProperty());
        textArea.prefHeightProperty().bind(textarea.prefHeightProperty());
        var s = new Separator();
        s.setPrefWidth(500);
        s.setOrientation(Orientation.HORIZONTAL);
        if (!vbox.getChildren().isEmpty())
          vbox.getChildren().add(s);
        vbox.getChildren().addAll(new Label(EditorApp.getEditorApp().leftColumn.getText(item)), textArea);
      }
    }

    var scrollpane = new ScrollPane(vbox);
    dialog.getDialogPane().setContent(scrollpane);
    dialog.getDialogPane().getButtonTypes().add(okButtonType);
    dialog.getDialogPane().lookupButton(okButtonType);

    dialog.showAndWait();
  }

  private Button createSaveButton(BiMap<TreeItem<Node>, EditableRectangle> map, Dialog<ButtonType> dialog) {
    var save = new Button("Save");

    save.setOnAction(_ -> {
      var chooser = new FileChooser();
      LocalDateTime now = LocalDateTime.now(ZoneId.systemDefault());
      DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd|HH:mm:ss");
      chooser.setInitialFileName(now.format(formatter));
      var file = chooser.showSaveDialog(this.getScene().getWindow());
      if(file!=null&&file.mkdir()){
        for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
          var rect = map.get(item);
          if (rect.getNode() instanceof JVG jvg) {
            try {
              Files.write(Paths.get(file.getAbsolutePath(), EditorApp.getEditorApp().leftColumn.getText(item)), jvg.toJsonString().getBytes());
            } catch (IOException e) {
              throw new RuntimeException(e);
            }
          }
        }

        dialog.close();
      };
    });
    return save;
  }

  private void showFrameData() {
    ButtonType okButtonType = ButtonType.OK;
    Dialog<ButtonType> dialog = new Dialog<>();

    var vbox = new VBox();
    var map = currentFrame.getRectBiMap();
    vbox.setSpacing(5);

    var save = new Button("Save");
    vbox.getChildren().add(save);
    save.setOnAction(_ -> {
      var chooser = new FileChooser();
      chooser.setInitialFileName("idle.act");
      var file = chooser.showSaveDialog(this.getScene().getWindow());
      if(file!=null) {
//        var json = new JsonObject();
//        for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
//          var rect = map.get(item);
//          var obj = extractJsonFromNode(rect);
//          json.put(EditorApp.getEditorApp().leftColumn.getText(item),obj);
//        }
        var json = getCurrentFrameJson();
        try {
          Files.write(Paths.get(file.getPath()), json.toString().getBytes());
        } catch (IOException e) {
          throw new RuntimeException(e);
        }
      }
      dialog.close();
    });

    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var rect = map.get(item);
      var json = extractJsonFromNode(rect);
      var textArea = new TextArea(json.toString());
      textArea.setWrapText(true);
      textArea.setEditable(false);
      textArea.setPrefHeight(100);
      var rotateNum = new TextField("" + json.getJsonArray(TransitTexture.JsonKeys.ROTATES.key()).size());
      rotateNum.setEditable(false);
      rotateNum.setPrefWidth(50);
      var hbox = new HBox(new Label("# of rotates in transforms:"), rotateNum);
      hbox.setSpacing(20);
      var s = new Separator();
      s.setPrefWidth(500);
      s.setOrientation(Orientation.HORIZONTAL);
      if (!vbox.getChildren().isEmpty())
        vbox.getChildren().add(s);
      vbox.getChildren().addAll(new Label(EditorApp.getEditorApp().leftColumn.getText(item)), hbox,
        new Label("Instant rotation data: "), textArea);
    }

    var scrollpane = new ScrollPane(vbox);
    dialog.getDialogPane().setContent(scrollpane);
    dialog.getDialogPane().getButtonTypes().add(okButtonType);
    dialog.getDialogPane().lookupButton(okButtonType);

    dialog.showAndWait();
  }

  JsonObject extractJsonFromNode(double timeInMillis, Node node) {
    var json = extractJsonFromNode(node);
    json.put(RotateJsonKeys.TIME.key(), timeInMillis);//time in millis
    return json;
  }

  JsonArray buildTransitionJson() {
    FXGL.<GameApp>getAppCast().update();
    var arrayNode = new JsonArray();
    keyFrames.sort(Comparator.comparingDouble(KeyFrame::getTimeInSeconds));
    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var animationData = new JsonArray();

      var jsons = keyFrames.stream().map(kf -> extractJsonFromNode(kf.getTimeInSeconds() * 1000, kf.getRectBiMap().get(item))).toList();
      animationData.addAll(new JsonArray(jsons));

      var rect = keyFrames.getFirst().getRectBiMap().get(item);
      var jsonNode = extractJsonFromNode(totalTime.getDouble() * 1000, rect);
      animationData.add(jsonNode);

      arrayNode.add(animationData);
    }
    return arrayNode;
  }

  void showTransitData() {
    ButtonType okButtonType = ButtonType.OK;
    Dialog<ButtonType> dialog = new Dialog<>();

    var vbox = new VBox();
    vbox.setSpacing(5);

    var save = new Button("Save");
    vbox.getChildren().add(save);
    save.setOnAction(_ -> {
      var chooser = new FileChooser();
      chooser.setInitialFileName("name.act");
      var file = chooser.showSaveDialog(this.getScene().getWindow());
      if(file!=null) {
        var json = getCurrentTransitionJson();

        try {
          Files.write(Paths.get(file.getPath()), json.toString().getBytes());
        } catch (IOException e) {
          throw new RuntimeException(e);
        }
      }
      dialog.close();
    });

    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var animationData = new JsonArray();

      var jsons = keyFrames.stream().map(kf -> extractJsonFromNode(kf.getTimeInSeconds() * 1000, kf.getRectBiMap().get(item))).toList();
      animationData.addAll(new JsonArray(jsons));

      var texture = keyFrames.getFirst().getRectBiMap().get(item);
      var jsonNode = extractJsonFromNode(totalTime.getDouble() * 1000, texture);
      animationData.add(jsonNode);

      var textArea = new TextArea(animationData.toString());
      textArea.setWrapText(true);
      textArea.setPrefHeight(100);
      textArea.setEditable(false);

      var rotateNum = new TextField("" + jsons.getFirst().getJsonArray(TransitTexture.JsonKeys.ROTATES.key()).size());
      rotateNum.setEditable(false);
      rotateNum.setPrefWidth(50);
      var hbox = new HBox(new Label("# of rotates in transforms:"), rotateNum);
      hbox.setSpacing(20);

      var s = new Separator();
      s.setPrefWidth(500);
      s.setOrientation(Orientation.HORIZONTAL);
      if (!vbox.getChildren().isEmpty())
        vbox.getChildren().add(s);

      vbox.getChildren().addAll(new Label(EditorApp.getEditorApp().leftColumn.getText(item)), hbox, textArea);
    }

    var scrollpane = new ScrollPane(vbox);
    dialog.getDialogPane().setContent(scrollpane);
    dialog.getDialogPane().getButtonTypes().add(okButtonType);
    dialog.getDialogPane().lookupButton(okButtonType);

    dialog.showAndWait();
  }

  public JsonObject getCurrentTransitionJson(){
    var json = new JsonObject();

    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var animationData = new JsonArray();

      var jsons = keyFrames.stream().map(kf -> extractJsonFromNode(kf.getTimeInSeconds() * 1000, kf.getRectBiMap().get(item))).toList();
      animationData.addAll(new JsonArray(jsons));

      var texture = keyFrames.getFirst().getRectBiMap().get(item);
      var jsonNode = extractJsonFromNode(totalTime.getDouble() * 1000, texture);
      animationData.add(jsonNode);

      json.put(EditorApp.getEditorApp().leftColumn.getText(item),animationData);
    }
    return json;
  }

  public JsonObject getCurrentFrameJson(){
    var json = new JsonObject();
    var map = currentFrame.getRectBiMap();
    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var rect = map.get(item);
      var obj = extractJsonFromNode(rect);
      json.put(EditorApp.getEditorApp().leftColumn.getText(item),obj);
    }
    return json;
  }
}
