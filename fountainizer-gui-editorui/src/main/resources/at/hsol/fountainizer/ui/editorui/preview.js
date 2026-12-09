// Added to the preview page by the editor (PreviewDocument). Marks the line of the editor's cursor and scrolls it
// into view. Lines carry their line number in the editor as data-line (counted from 0); empty lines have no element,
// so the cursor on an empty line marks the closest line before it.

var fountainizerCursorLine = -1;

function fountainizerFollowLine(lineNr) {
  fountainizerCursorLine = lineNr;
  fountainizerMarkCursorLine(true);
}

function fountainizerMarkCursorLine(scroll) {
  var previous = document.querySelectorAll('#document .cursor-line');
  for (var i = 0; i < previous.length; i++) {
    previous[i].classList.remove('cursor-line');
  }
  var element = fountainizerElementOfLine(fountainizerCursorLine);
  if (!element) {
    return;
  }
  element.classList.add('cursor-line');
  if (scroll && !fountainizerIsVisible(element)) {
    element.scrollIntoView({ block: 'center' });
  }
}

/** The element of the line, or of the closest line before it that has one. */
function fountainizerElementOfLine(lineNr) {
  var lines = document.querySelectorAll('#document [data-line]');
  var best = null;
  for (var i = 0; i < lines.length; i++) {
    if (Number(lines[i].getAttribute('data-line')) <= lineNr) {
      best = lines[i];
    } else {
      break;
    }
  }
  return best;
}

function fountainizerIsVisible(element) {
  var box = element.getBoundingClientRect();
  return box.top >= 0 && box.bottom <= window.innerHeight;
}


// Editor and preview scroll together (spec, 4.42): a line of the editor, with a fraction, as a place in the page and
// back. Between two lines that have elements the place is shared out evenly; before the first, from the top of the
// page (title and character page).
var fountainizerLines = null;
window.addEventListener('resize', function () { fountainizerLines = null; });

function fountainizerLineList() {
  if (fountainizerLines === null) {
    fountainizerLines = [];
    var elements = document.querySelectorAll('#document [data-line]');
    for (var i = 0; i < elements.length; i++) {
      fountainizerLines.push({
        line: Number(elements[i].getAttribute('data-line')),
        top: elements[i].getBoundingClientRect().top + window.scrollY
      });
    }
  }
  return fountainizerLines;
}

/** Where line (with a fraction) of the editor is in the page, in px from its top. */
function fountainizerPlaceOfLine(line) {
  var lines = fountainizerLineList();
  if (lines.length === 0) {
    return 0;
  }
  var before = { line: 0, top: 0 };
  for (var i = 0; i < lines.length; i++) {
    var next = lines[i];
    if (next.line > line) {
      if (next.line === before.line) {
        return next.top;
      }
      return before.top + (line - before.line) / (next.line - before.line) * (next.top - before.top);
    }
    before = next;
  }
  return before.top + (line - before.line) * 20; // after the last element: about a line each
}

/** The line (with a fraction) of the editor at the top of the page as it is scrolled now. */
function fountainizerTopLine() {
  var lines = fountainizerLineList();
  var y = window.scrollY;
  var before = { line: 0, top: 0 };
  for (var i = 0; i < lines.length; i++) {
    var next = lines[i];
    if (next.top > y) {
      if (next.top === before.top) {
        return next.line;
      }
      return before.line + (y - before.top) / (next.top - before.top) * (next.line - before.line);
    }
    before = next;
  }
  return before.line + (y - before.top) / 20;
}

function fountainizerScrollToLine(line) {
  window.scrollTo(0, fountainizerPlaceOfLine(line));
}

/** The line of the editor of the element at x, y (in the page's px); -1 for none (spec, 4.43). */
function fountainizerLineAt(x, y) {
  for (var element = document.elementFromPoint(x, y); element; element = element.parentElement) {
    if (element.hasAttribute && element.hasAttribute('data-line')) {
      return Number(element.getAttribute('data-line'));
    }
  }
  return -1;
}
