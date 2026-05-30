package com.bankguard.ui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.PieChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;

public final class UiKit {
    private UiKit() {}

    public static Scene scene(Pane root) {
        Scene s = new Scene(root, 1280, 800);
        s.getStylesheets().add(UiKit.class.getResource("/darktheme.css").toExternalForm());
        return s;
    }

    public static Label title(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("title");
        return l;
    }

    public static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        return l;
    }

    public static VBox card(Node... children) {
        VBox box = new VBox(12, children);
        box.getStyleClass().add("card");
        box.setPadding(new Insets(18));
        return box;
    }

    public static Button primary(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("primary");
        b.setMaxWidth(Double.MAX_VALUE);
        return b;
    }

    public static Button ghost(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("ghost");
        return b;
    }

    public static Label badge(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("badge");
        return l;
    }

    public static PieChart pie(String title, int a, int b, String an, String bn) {
        PieChart chart = new PieChart();
        chart.setTitle(title);
        chart.getData().addAll(new PieChart.Data(an, Math.max(0, a)), new PieChart.Data(bn, Math.max(0, b)));
        chart.setLegendVisible(true);
        return chart;
    }
}
