module fountainizer.web {
    requires fountainizer.api;
    requires fountainizer.parser;
    requires fountainizer.printer.pdf;
    requires spring.boot;
    requires spring.boot.autoconfigure;
    requires spring.context;
    requires spring.beans;
    requires spring.core;
    requires spring.web;
    requires spring.websocket;
    requires com.fasterxml.jackson.databind;
    requires org.slf4j;
    requires energa.core;
    requires energa.presence;
}
