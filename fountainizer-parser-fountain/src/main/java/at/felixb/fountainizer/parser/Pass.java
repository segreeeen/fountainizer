package at.felixb.fountainizer.parser;

public abstract class Pass<T> {
    public abstract T apply(T parserObject);
}
