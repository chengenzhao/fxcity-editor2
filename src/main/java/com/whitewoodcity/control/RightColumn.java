package com.whitewoodcity.control;

import module javafx.controls;
import com.almasb.fxgl.dsl.FXGL;
import com.whitewoodcity.fxcityeditor.EditorApp;
import com.whitewoodcity.fxcityeditor.GameApp;
import com.whitewoodcity.node.EditableRectangle;
import com.whitewoodcity.node.NumberField;
import io.javafx.whitewoodcity.jvg.JVG;
import javafx.stage.Screen;
import javafx.util.StringConverter;

public class RightColumn extends GridPane {

  private EditableRectangle rect = null;

  ChoiceBox<TreeItem<Node>> choiceBox = new ChoiceBox<>();
  CheckBox visible = new CheckBox();
  Button multiple = new Button("*");
  Button division = new Button("/");
  NumberField factor = new NumberField(1, 100);
  NumberField xField = new NumberField(-(int) Screen.getPrimary().getBounds().getWidth(), (int) Screen.getPrimary().getBounds().getWidth());
  NumberField yField = new NumberField(-(int) Screen.getPrimary().getBounds().getHeight(), (int) Screen.getPrimary().getBounds().getHeight());
  Slider opacity = new Slider(0,1,1);

  private final int unchangedRows = 9;

  public RightColumn() {
    this.setPadding(new Insets(10));
    this.setVgap(10);
    this.setHgap(10);
    this.add(new Label("Temporary data:"), 0,0,2,1);
    this.add(new Label("Visible:"), 0, 1);
    this.add(new HBox(visible, new Label(" Preview only")), 1, 1);
    this.add(new Label("Editable data:"), 0,2,2,1);
    this.add(new Label("Parent:"), 0, 3);
    this.add(choiceBox, 1, 3);
    this.add(new HBox(multiple, division), 0, 4);
    this.add(factor, 1, 4);
    this.add(new Label("X:"), 0, 5);
    this.add(xField, 1, 5);
    this.add(new Label("Y:"), 0, 6);
    this.add(yField, 1, 6);
    this.add(new Label("Opacity:"),0,7);
    this.add(opacity, 1, 7);
    this.add(new Label("Rotate data:"), 0, 8,2,1);

    factor.setText("1.1");
    factor.setPrefWidth(100);

    opacity.setShowTickLabels(true);
    opacity.setShowTickMarks(true);
    opacity.setMajorTickUnit(0.1);

    yField.disableProperty().bind(xField.disableProperty());
    opacity.disableProperty().bind(xField.disableProperty());
  }

  public void unbind() {

    choiceBox.setOnAction(null);
    choiceBox.getItems().clear();
    choiceBox.setValue(null);

    if (rect != null) {
      rect.mouseTransparentProperty().unbind();
      visible.selectedProperty().unbindBidirectional(rect.getNode().visibleProperty());
      opacity.valueProperty().unbindBidirectional(rect.getNode().opacityProperty());
      xField.valueProperty().unbindBidirectional(rect.xProperty());
      yField.valueProperty().unbindBidirectional(rect.yProperty());
    }

    var unchangedItemsNumbers = unchangedRows * 2 - 3;//minus how many column spans > 1
    this.getChildren().remove(unchangedItemsNumbers, this.getChildren().size());

    multiple.setOnAction(null);
    division.setOnAction(null);

  }

  public void update() {
    unbind();

    rect = FXGL.<GameApp>getAppCast().getCurrentRect();
    if (rect == null) {
      choiceBox.setDisable(true);
      visible.setDisable(true);
      visible.setSelected(false);
      multiple.setDisable(true);
      division.setDisable(true);
      xField.setDisable(true);//entityX -> xField
      return;
    } else {
      choiceBox.setDisable(false);
      visible.setDisable(false);
      multiple.setDisable(false);
      division.setDisable(false);
      xField.setDisable(false);
    }

    choiceBox.getItems().add(null);
    choiceBox.getItems().addAll(EditorApp.getEditorApp().leftColumn.getTreeItems());

    removeTextureFromItems(choiceBox.getItems(), rect);

    var map = EditorApp.getEditorApp().bottomPane.currentFrame.getRectBiMap().inverse();

    choiceBox.setValue(map.get(rect.parent()));

    choiceBox.setConverter(new StringConverter<>() {

      @Override
      public String toString(TreeItem<Node> item) {
        return item == null ? "" : EditorApp.getEditorApp().leftColumn.getText(item);
      }

      @Override
      public TreeItem<Node> fromString(String string) {
        return choiceBox.getItems().stream()
          .filter(item -> EditorApp.getEditorApp().leftColumn.getText(item).equals(string))
          .findFirst().orElse(null);
      }
    });

    choiceBox.setOnAction(_ -> {
      var child = map.get(rect);
      var parent = choiceBox.getValue();
      EditorApp.getEditorApp().bottomPane.setParent(child, parent);
      update();
    });

    visible.selectedProperty().bindBidirectional(rect.getNode().visibleProperty());
    opacity.valueProperty().bindBidirectional(rect.getNode().opacityProperty());
    rect.mouseTransparentProperty().bind(visible.selectedProperty().map(s -> !s));
    xField.valueProperty().bindBidirectional(rect.xProperty());
    yField.valueProperty().bindBidirectional(rect.yProperty());

    xField.valueProperty().addListener((_, _, newV) -> {
      var r = rect.getRotation();
      var v = newV.doubleValue();
      if (r.getPivotX() > v + rect.getWidth()) r.setPivotX(v + rect.getWidth());
      if (r.getPivotX() < v) r.setPivotX(v);
      rect.update();
    });
    yField.valueProperty().addListener((_, _, newV) -> {
      var r = rect.getRotation();
      var v = newV.doubleValue();
      if (r.getPivotY() > v + rect.getHeight()) r.setPivotY(v + rect.getHeight());
      if (r.getPivotY() < v) r.setPivotY(v);
      rect.update();
    });

    multiple.setOnAction(_ -> multiply(factor.getDouble()));
    division.setOnAction(_ -> multiply(1.0 / factor.getDouble()));

    this.add(new Label("PivotX:"), 0, unchangedRows);
    var pivotX = new NumberField(Integer.MIN_VALUE, Integer.MAX_VALUE);
    pivotX.setPrefWidth(100);
    pivotX.valueProperty().bindBidirectional(rect.getRotation().pivotXProperty());
    pivotX.valueProperty().addListener((_, _, newV) -> {
      if(rect == null) return;
      if (newV.doubleValue() > rect.getX() + rect.getWidth()) pivotX.valueProperty().set(rect.getX() + rect.getWidth());
      if (newV.doubleValue() < rect.getX()) pivotX.valueProperty().set(rect.getX());
      rect.update();
    });
    this.add(pivotX, 1, unchangedRows);

    this.add(new Label("PivotY:"), 0, unchangedRows + 1);
    var pivotY = new NumberField(Integer.MIN_VALUE, Integer.MAX_VALUE);
    pivotY.prefWidthProperty().bind(pivotX.prefWidthProperty());
    pivotY.valueProperty().bindBidirectional(rect.getRotation().pivotYProperty());
    pivotY.valueProperty().addListener((_, _, newV) -> {
      if(rect == null) return;
      if (newV.doubleValue() > rect.getY() + rect.getHeight())
        pivotY.valueProperty().set(rect.getY() + rect.getHeight());
      if (newV.doubleValue() < rect.getY()) pivotY.valueProperty().set(rect.getY());
      rect.update();
    });
    this.add(pivotY, 1, unchangedRows + 1);

    this.add(new Label("Angle:"), 0, unchangedRows + 2);
    var angle = new NumberField(0, 720);
    angle.prefWidthProperty().bind(pivotX.prefWidthProperty());
    angle.valueProperty().bindBidirectional(rect.getRotation().angleProperty());
    angle.setOnAction(_ -> rect.update());
    this.add(angle, 1, unchangedRows + 2);

    for (int j = 1; j < rect.getRotates().size(); j++) {

      var rotate = rect.getRotates().get(j);
      int i = j - 1;

      this.add(new Separator(), 0, unchangedRows + 3 + 4 * i, 2, 1);

      this.add(new Label("PivotX:"), 0, unchangedRows + 4 + i * 4);
      var px = new TextField();
      px.prefWidthProperty().bind(pivotX.prefWidthProperty());
      px.textProperty().bind(rotate.pivotXProperty().map(p -> p.doubleValue() + ""));
      px.setEditable(false);
      this.add(px, 1, unchangedRows + 4 + i * 4);

      this.add(new Label("PivotY:"), 0, unchangedRows + 5 + i * 4);
      var py = new TextField();
      py.prefWidthProperty().bind(px.prefWidthProperty());
      py.textProperty().bind(rotate.pivotYProperty().map(p -> p.doubleValue() + ""));
      py.setEditable(false);
      this.add(py, 1, unchangedRows + 5 + i * 4);

      this.add(new Label("Angle:"), 0, unchangedRows + 6 + i * 4);
      var af = new TextField();
      af.prefWidthProperty().bind(px.prefWidthProperty());
      af.textProperty().bind(rotate.angleProperty().map(a -> a.doubleValue() + ""));
      af.setEditable(false);
      this.add(af, 1, unchangedRows + 6 + i * 4);
    }
  }

  private void removeTextureFromItems(ObservableList<TreeItem<Node>> items, EditableRectangle rect) {
    var map = EditorApp.getEditorApp().bottomPane.currentFrame.getRectBiMap();
    for (var child : rect.children()) {
      removeTextureFromItems(items, child);
    }
    var item = map.inverse().get(rect);
    items.remove(item);
  }

  private void multiply(double f) {
    var item = EditorApp.getEditorApp().bottomPane.currentFrame.getRectBiMap().inverse().get(rect);
    for (var kf : EditorApp.getEditorApp().bottomPane.keyFrames) {
      var rect = kf.getRectBiMap().get(item);
      var node = rect.getNode();
      switch (node) {
        case JVG jvg -> {
          var xy = jvg.getXY();
          jvg.trim().zoom(f).move(xy);
          var d = jvg.getDimension();
          rect.setWidth(d.getWidth());
          rect.setHeight(d.getHeight());
        }
        case ImageView imageView -> {
          imageView.setFitWidth(imageView.getFitWidth() * f);
          imageView.setFitHeight(imageView.getFitHeight() * f);
          rect.setWidth(imageView.getFitWidth());
          rect.setHeight(imageView.getFitHeight());
        }
        default -> {
        }
      }
      var r = rect.getRotation();
      r.setPivotX((r.getPivotX() - rect.getX()) * f + rect.getX());
      r.setPivotY((r.getPivotY() - rect.getY()) * f + rect.getY());
      rect.update();
    }

  }
}
