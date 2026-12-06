package com.whitewoodcity.control;

import module io.vertx.core;
import module java.base;
import module javafx.controls;
import com.almasb.fxgl.dsl.FXGL;
import com.whitewoodcity.fxcityeditor.EditorApp;
import com.whitewoodcity.fxcityeditor.GameApp;
import com.whitewoodcity.node.EditableRectangle;
import io.javafx.whitewoodcity.jvg.JVG;
import io.javafx.whitewoodcity.jvg.JsonKeys;
import io.javafx.whitewoodcity.transition.FrameJsonKeys;
import io.javafx.whitewoodcity.transition.RotateJsonKeys;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.image.Image;

public class MainMenu extends MenuBar {
  Menu fileMenu = new Menu("Files");
  MenuItem save = new MenuItem("Save");
  MenuItem load = new MenuItem("Load");
  MenuItem export = new MenuItem("Export");
  MenuItem clear = new MenuItem("Clear");
  MenuItem clearBitmap = new MenuItem("Clear bitmaps ");

  Menu settingMenu = new Menu("Settings");
  MenuItem globalSetting = new MenuItem("Dev Setting");
  MenuItem solid = new MenuItem("Solid");
  MenuItem improveFill = new MenuItem("Improve Fill");

  public static final String DELETE_BUTTON_PREFIX = "deleteButton";
  public static final String NAME = "name";
  public static final String JSON = "json";
  public static final String ITEMS = "items";
  public static final String KEY_FRAMES = "keyFrames";
  public static final String INHERITANCE = "inheritance";
  public static final String TOTAL_TIME = "totalTime";

  public MainMenu() {
    fileMenu.getItems().addAll(save, load, export, clear, clearBitmap);
    settingMenu.getItems().addAll(globalSetting, solid, improveFill);
    this.getMenus().addAll(fileMenu, settingMenu);

    load.setOnAction(_ -> {
      var fileChooser = new FileChooser();
      fileChooser.setTitle("What file would you like to load?");
      fileChooser.getExtensionFilters().addAll(new FileChooser.ExtensionFilter("jvg & bitmap files", "*.jvg", "*.ajvg", "*.png", "*.jpg", "*.gif"));
      var window = this.getScene().getWindow();
      var file = fileChooser.showOpenDialog(window);
      if (file != null) {
        try {
          switch (file.getName()) {
            case String s when s.toLowerCase().endsWith(".ajvg") -> {
              clear();
              var jsonString = Files.readString(Paths.get(file.getPath()));
              var json = new JsonObject(jsonString);
              var items = json.getJsonArray(ITEMS);
              var frames = json.getJsonArray(KEY_FRAMES);
              var inheritance = json.getJsonArray(INHERITANCE);
              var totalTime = json.containsKey(TOTAL_TIME) ? json.getDouble(TOTAL_TIME) : 1.0;
              //build items
              for (var obj : items) {
                if (obj instanceof JsonObject object) {
                  buildItem(object.getString(NAME), object.getJsonArray(JSON).toString());
                }
              }
              //build key frames
              frames.getJsonArray(0).stream().skip(1).filter(JsonObject.class::isInstance)
                  .map(JsonObject.class::cast).forEach(e -> {
                    var time = e.getNumber("time").doubleValue();
                    EditorApp.getEditorApp().bottomPane.buildKeyFrame(time);
                  });

              //creat inheritance relation
              for (int i = 0; i < inheritance.size(); i++) {
                var item = EditorApp.getEditorApp().leftColumn.getTreeItems().get(i);
                var pi = inheritance.getNumber(i).intValue();
                if (pi >= 0) {
                  var parent = EditorApp.getEditorApp().leftColumn.getTreeItems().get(pi);
                  EditorApp.getEditorApp().bottomPane.setParent(item, parent);
                }
              }

              //adjust total time
              EditorApp.getEditorApp().bottomPane.totalTime.setText(totalTime + "");

              for (int i = 0; i < frames.size(); i++) {
                var kfs = frames.getJsonArray(i);
                var item = EditorApp.getEditorApp().leftColumn.getTreeItems().get(i);
                for (int j = 0; j < kfs.size(); j++) {
                  var rect = EditorApp.getEditorApp().bottomPane.keyFrames.get(j).getRectBiMap().get(item);
                  var dataJson = kfs.getJsonObject(j);
                  rect.setX(dataJson.getDouble(RotateJsonKeys.X.key()));
                  rect.setY(dataJson.getDouble(RotateJsonKeys.Y.key()));
                  if (dataJson.containsKey(RotateJsonKeys.OPACITY.key())) {
                    rect.getNode().setOpacity(dataJson.getDouble(RotateJsonKeys.OPACITY.key()));
                  }
                  var r = dataJson.getJsonArray(RotateJsonKeys.ROTATES.key()).getJsonObject(0);
                  rect.getRotation().setPivotX(r.getDouble(RotateJsonKeys.PIVOT_X.key()));
                  rect.getRotation().setPivotY(r.getDouble(RotateJsonKeys.PIVOT_Y.key()));
                  rect.getRotation().setAngle(r.getDouble(RotateJsonKeys.ANGLE.key()));
                  rect.update();
                }
              }

              //remove last keyframe which is only generated for recycling animation purpose
              EditorApp.getEditorApp().bottomPane.getChildren().stream().filter(Button.class::isInstance)
                  .map(Button.class::cast).filter(b -> b.getId() != null && b.getId().startsWith(DELETE_BUTTON_PREFIX)).toList()
                  .getLast().fire();
            }
            case String s when s.toLowerCase().endsWith(".jvg") -> {
              var jsonString = Files.readString(Paths.get(file.getPath()));
              buildItem(file.getName(), jsonString);
            }
            case
                String s when s.toLowerCase().endsWith(".png") || s.toLowerCase().endsWith(".jpg") || s.toLowerCase().endsWith(".gif") -> {
              var image = new Image(file.toURI().toString());
              buildItem(file.getName(), image);
            }
            default -> {
            }
          }
        } catch (IOException e) {
          throw new RuntimeException(e);
        }
      }
    });

    clear.setOnAction(_ -> clear());
    clearBitmap.setOnAction(_ -> clearBitmap());

    save.setOnAction(_ -> {
      clearBitmap();
      var fileChooser = new FileChooser();
      fileChooser.setTitle("What file would you like to save?");
      fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("ajvg files", "*.ajvg"));
      fileChooser.setInitialFileName("config");
      var file = fileChooser.showSaveDialog(this.getScene().getWindow());
      if (file == null) return;
      try {
        var json = new JsonObject();
        json.put(ITEMS, buildItemJson());
        json.put(KEY_FRAMES, EditorApp.getEditorApp().bottomPane.buildTransitionJson());
        json.put(INHERITANCE, buildInheritanceJson());
        json.put(TOTAL_TIME, EditorApp.getEditorApp().bottomPane.totalTime.getValue());
        Files.write(Paths.get(file.getPath()), json.toString().getBytes());
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    });

    export.setOnAction(_->{
      clearBitmap();
      var fileChooser = new FileChooser();
      fileChooser.setTitle("What file would you like to save?");
      fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("json files", "*.json"));
      fileChooser.setInitialFileName("sprite");
      var file = fileChooser.showSaveDialog(this.getScene().getWindow());
      if (file == null) return;
      try {
        var json = new JsonObject();
        var jvg = new JsonObject();
        var order = new JsonArray();
        var rotateCount = new JsonObject();

        for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
          var rect = EditorApp.getEditorApp().bottomPane.keyFrames.getFirst().getRectBiMap().get(item);
          if (rect.getNode() instanceof JVG node) {
            var filename = EditorApp.getEditorApp().leftColumn.getText(item);
            jvg.put(filename,node.toJson());
            order.add(0,filename);
            rotateCount.put(filename, node.getTransforms().size());
          }
        }
        json.put(JsonKeys.JVG.key(), jvg);
        json.put(JsonKeys.ORDER.key(), order);
        json.put(JsonKeys.ROTATE_COUNT.key(), rotateCount);

        var bottomPane = EditorApp.getEditorApp().bottomPane;
        var action = bottomPane.keyFrames.size() ==1 ? bottomPane.getCurrentFrameJson():bottomPane.getCurrentTransitionJson();
        var actions = new JsonObject();
        actions.put(FrameJsonKeys.DEFAULT_TRANSITION_NAME.key(), action);
        json.put(JsonKeys.ACTIONS.key(), actions);

        Files.write(Paths.get(file.getPath()), json.toString().getBytes());
      } catch (IOException e) {
        throw new RuntimeException(e);
      }
    });

    globalSetting.setOnAction(_ -> {
      FXGL.<GameApp>getAppCast().globalSettingStage.show();
    });

    solid.setOnAction(_ -> {
      for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
        EditorApp.getEditorApp().bottomPane.keyFrames.stream()
            .map(kf -> kf.getRectBiMap().get(item).getNode())
            .filter(n -> n instanceof JVG)
            .map(JVG.class::cast)
            .forEach(JVG::solid);
      }
    });

    improveFill.setOnAction(_ -> {
      for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
        EditorApp.getEditorApp().bottomPane.keyFrames.stream()
            .map(kf -> kf.getRectBiMap().get(item).getNode())
            .filter(n -> n instanceof JVG)
            .map(JVG.class::cast)
            .forEach(JVG::improveFill);
      }
    });
  }

  JsonArray buildInheritanceJson() {
    var indexes = EditorApp.getEditorApp().leftColumn.getTreeItems().stream().map(item -> {
      var map = EditorApp.getEditorApp().bottomPane.keyFrames.getFirst().getRectBiMap();
      var rect = map.get(item);
      if (rect.parent() == null) return -1;
      var parentItem = map.inverse().get(rect.parent());
      return EditorApp.getEditorApp().leftColumn.getTreeItems().indexOf(parentItem);
    }).toList();
    return new JsonArray(indexes);
  }

  private void buildItem(String itemName, Object material) {
    var app = EditorApp.getEditorApp();
    var item = app.leftColumn.addNode(itemName);
    app.bottomPane.keyFrames.forEach(f -> {
      var node = switch (material) {
        case Image image -> new ImageView(image);
        case String json -> new JVG(json).trim();
        default -> null;
      };
      if (node != null)
        f.getRectBiMap().put(item, createRect(node));
    });
    FXGL.<GameApp>getAppCast().update();
  }

  JsonArray buildItemJson() {
    var arrayNode = new JsonArray();

    for (var item : EditorApp.getEditorApp().leftColumn.getTreeItems()) {
      var node = EditorApp.getEditorApp().bottomPane.keyFrames.getFirst().getRectBiMap().get(item).getNode();
      switch (node) {
        case JVG jvg -> {
          var json = new JsonObject();
          json.put(JSON, new JsonArray(jvg.toJsonString()));
          json.put(NAME, EditorApp.getEditorApp().leftColumn.getText(item));
          arrayNode.add(json);
        }
        case ImageView view -> {
          //todo
        }
        default -> {
        }
      }
    }

    return arrayNode;
  }

  public void clear() {
    var editor = EditorApp.getEditorApp();
    var list = new ArrayList<Button>();

    var stream0 = editor.bottomPane.getChildren().stream();
    var stream1 = editor.leftColumn.getTreeItems().stream().map(TreeItem::getValue)
        .filter(HBox.class::isInstance).map(HBox.class::cast)
        .flatMap(e -> e.getChildren().stream());

    Stream.concat(stream0, stream1)
        .filter(Button.class::isInstance).map(Button.class::cast)
        .filter(b -> b.getId() != null & b.getId().startsWith(DELETE_BUTTON_PREFIX))
        .forEach(list::add);

    list.forEach(Button::fire);
  }

  public void clearBitmap() {
    var editor = EditorApp.getEditorApp();
    var list = new ArrayList<Button>();
    editor.leftColumn.getTreeItems().stream().filter(item -> editor.bottomPane.keyFrames.getFirst().getRectBiMap().get(item).getNode() instanceof ImageView)
        .map(TreeItem::getValue)
        .filter(HBox.class::isInstance).map(HBox.class::cast)
        .flatMap(e -> e.getChildren().stream()).filter(Button.class::isInstance).map(Button.class::cast)
        .filter(b -> b.getId() != null & b.getId().startsWith(DELETE_BUTTON_PREFIX))
        .forEach(list::add);
    list.forEach(Button::fire);
  }

  public EditableRectangle createRect(Node node) {
    var rect = new EditableRectangle(node);

    switch (node) {
      case JVG jvg -> {
        var d = jvg.getDimension();
        rect.setWidth(d.getWidth());
        rect.setHeight(d.getHeight());

        var xy = jvg.getXY();
        rect.setX(xy.getX());
        rect.setY(xy.getY());
      }
      case ImageView imageView -> {
        imageView.setFitWidth(imageView.getImage().getWidth());
        imageView.setFitHeight(imageView.getImage().getHeight());
        rect.setWidth(imageView.getFitWidth());
        rect.setHeight(imageView.getFitHeight());
        rect.setX(imageView.getX());
        rect.setY(imageView.getY());
      }
      default -> {
      }
    }

    return rect;
  }

}
