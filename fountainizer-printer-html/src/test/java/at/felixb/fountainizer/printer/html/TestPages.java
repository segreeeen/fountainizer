package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.printer.page.AddedPages;
import at.felixb.fountainizer.core.api.printer.page.Alignment;
import at.felixb.fountainizer.core.api.printer.page.Block;
import at.felixb.fountainizer.core.api.printer.page.Cell;
import at.felixb.fountainizer.core.api.printer.page.Column;
import at.felixb.fountainizer.core.api.printer.page.PageContent;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.printer.page.Row;
import at.felixb.fountainizer.core.api.printer.page.Width;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import java.util.List;
import java.util.Set;

/** Added pages for the tests: plain records for the interfaces, and short ways to write them. */
final class TestPages {

    record TestColumn(Width width) implements Column {
    }

    record TestCell(String text, int column, int span, Alignment alignment, Set<TextEmphasis> emphasis)
            implements Cell {
    }

    record TestRow(List<TestCell> cells) implements Row {
    }

    record TestBlock(int spaceBefore, List<TestRow> rows) implements Block {
    }

    record TestPage(List<TestColumn> columns, List<TestBlock> blocks) implements PageContent {
    }

    /** The same pages for every script, at {@code place}. */
    record TestAdded(Place place, List<TestPage> pages) implements AddedPages {
        @Override
        public List<? extends PageContent> pages(ParserResult script) {
            return pages;
        }
    }

    private TestPages() {
    }

    static TestColumn fit() {
        return new TestColumn(Width.FIT);
    }

    static TestColumn fill() {
        return new TestColumn(Width.FILL);
    }

    /** A plain text, left aligned, in one column. */
    static TestCell cell(String text, int column) {
        return new TestCell(text, column, 1, Alignment.LEFT, Set.of());
    }

    static TestRow row(TestCell... cells) {
        return new TestRow(List.of(cells));
    }

    static TestBlock block(int spaceBefore, TestRow... rows) {
        return new TestBlock(spaceBefore, List.of(rows));
    }

    static TestPage page(List<TestColumn> columns, TestBlock... blocks) {
        return new TestPage(columns, List.of(blocks));
    }

    static TestAdded added(Place place, TestPage... pages) {
        return new TestAdded(place, List.of(pages));
    }

    /** One page after the title page with a single line, "Characters". */
    static List<TestAdded> onePage() {
        return List.of(added(Place.AFTER_TITLE_PAGE, page(List.of(fill()), block(0, row(cell("Characters", 0))))));
    }
}
