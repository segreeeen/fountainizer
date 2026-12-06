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

// the page is paginated again when the window size changes; the mark has to follow
window.addEventListener('resize', function () { fountainizerMarkCursorLine(false); });
