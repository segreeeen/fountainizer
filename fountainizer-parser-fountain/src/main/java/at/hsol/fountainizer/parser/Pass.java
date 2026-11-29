package at.hsol.fountainizer.parser;

public abstract class Pass<T> {
    public abstract T apply(T parserObject);
}
