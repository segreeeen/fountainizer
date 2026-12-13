package at.felixb.fountainizer.parser;

import java.util.ArrayList;
import java.util.List;

public class Pipeline<T> {
    private final List<Pass<T>> passes = new ArrayList<>();

    public Pipeline<T> add(Pass<T> pass) {
        passes.add(pass);
        return this;
    }

    public T apply(T parserObject) {
        T current = parserObject;
        for (Pass<T> pass : passes) {
            current = pass.apply(current);  // output of one = input of next
        }
        return current;
    }
}
