package com.capswriter;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * 简单的 GUI 测试
 */
public class SimpleGUI extends Application {
    
    @Override
    public void start(Stage primaryStage) throws Exception {
        primaryStage.setTitle("CapsWriter Offline - 测试界面");
        
        // 创建界面元素
        Label titleLabel = new Label("CapsWriter Offline");
        titleLabel.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");
        
        TextArea textArea = new TextArea();
        textArea.setPromptText("识别结果将显示在这里...");
        textArea.setPrefRowCount(10);
        
        Button testButton = new Button("测试按钮");
        testButton.setOnAction(e -> {
            textArea.appendText("GUI 界面正常工作！\n");
        });
        
        // 布局
        VBox root = new VBox(10);
        root.setPadding(new Insets(20));
        root.setAlignment(Pos.CENTER);
        root.getChildren().addAll(titleLabel, textArea, testButton);
        
        // 创建场景
        Scene scene = new Scene(root, 600, 400);
        primaryStage.setScene(scene);
        primaryStage.show();
        
        System.out.println("GUI 界面启动成功！");
    }
    
    public static void main(String[] args) {
        launch(args);
    }
}
