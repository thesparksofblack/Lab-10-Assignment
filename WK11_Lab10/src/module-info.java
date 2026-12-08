module wk11.lab10 {
    requires java.sql;
    requires javafx.controls;
    requires javafx.graphics;

    opens application to javafx.graphics;
    exports application;
    exports com.rv.week12.model;
    exports com.rv.week12.service;
    exports com.rv.week12.dao;
}