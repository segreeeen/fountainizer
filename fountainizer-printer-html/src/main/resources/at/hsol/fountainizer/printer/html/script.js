 function createPage(extraClass) {
      const page = document.createElement('div');
      page.className = 'page' + (extraClass ? ' ' + extraClass : '');
      return page;
    }

    // Build logical blocks:
    // - Titlepage blocks.
    // - Dialogue blocks: CHARACTER + following PARENTHETICAL/DIALOGUE/lyrics sung in the dialogue.
    // - Single-element blocks for others (heading, action, transition, etc.)
    function buildBlocks(source) {
      const blocks = [];
      const children = Array.from(source.children);
      let i = 0;

      while (i < children.length) {
        const el = children[i];

        // Title page and character page: each on its own page
        if (el.classList.contains('titlepage') || el.classList.contains('characterpage')) {
          blocks.push({ type: 'standalone', pageClass: el.classList.contains('titlepage') ? 'titlepage' : 'characterpage', nodes: [el] });
          i++;
          continue;
        }

        // Page break (===): what follows starts a new page
        if (el.classList.contains('pagebreak')) {
          blocks.push({ type: 'pagebreak', nodes: [el] });
          i++;
          continue;
        }

        // Dialogue block: character + (parenthetical/dialogue/lyrics in dialogue)+
        if (el.classList.contains('character')) {
          const group = [el];
          let j = i + 1;
          while (j < children.length) {
            const next = children[j];
            if (!next.classList) break;
            if (next.classList.contains('dialogue') || next.classList.contains('parenthetical')
                || next.classList.contains('in-dialogue')) {
              group.push(next);
              j++;
            } else {
              break;
            }
          }
          blocks.push({ type: 'block', nodes: group, isDialogue: true });
          i = j;
          continue;
        }

        // Fallback: single element block
        blocks.push({ type: 'block', nodes: [el] });
        i++;
      }

      return blocks;
    }

    // Character page: rows that do not fit continue on the next page, under the repeated column header
    // (like the character index in the PDF).
    function paginateCharacters(src, docEl) {
      const inner = src.querySelector('.characterpage') || src;
      const heading = inner.querySelector('h1');
      const table = inner.querySelector('table');
      const rows = Array.from(table.tBodies[0].rows);
      let page;
      let tbody;

      function newPage(withHeading) {
        page = createPage('characterpage');
        const box = document.createElement('div');
        box.className = 'characterpage';
        if (withHeading && heading) box.appendChild(heading.cloneNode(true));
        const t = table.cloneNode(false);
        if (table.tHead) t.appendChild(table.tHead.cloneNode(true));
        tbody = document.createElement('tbody');
        t.appendChild(tbody);
        box.appendChild(t);
        page.appendChild(box);
        docEl.appendChild(page);
      }

      newPage(true);
      for (const row of rows) {
        tbody.appendChild(row.cloneNode(true));
        if (page.scrollHeight > page.clientHeight && tbody.rows.length > 1) {
          tbody.removeChild(tbody.lastChild);
          newPage(false);
          tbody.appendChild(row.cloneNode(true));
        }
      }
    }

    function addPageNumbers() {
      const numbered = document.getElementById('document').dataset.pageNumbers !== 'false';
      const pages = Array.from(document.querySelectorAll('.document .page'));
      let num = 1;
      pages.forEach(page => {
        // Skip title page and character page from numbering
        if (page.classList.contains('titlepage') || page.classList.contains('characterpage')) {
          const existing = page.querySelector('.page-number');
          if (existing) existing.remove();
          return;
        }

        const existing = page.querySelector('.page-number');
        if (existing) existing.remove();

        if (!numbered) return;

        const label = document.createElement('div');
        label.className = 'page-number';
        label.textContent = num++;
        page.appendChild(label);
      });
    }

    // Normal blocks are placed by measuring, not by trying. Appending a block and asking the page whether it
    // overflows lays the document out again every time (about 1500 times for 150 pages). Instead all blocks are
    // laid out once in a measuring page without a fixed height, all positions are read in one go, and the pages are
    // filled from them. A block starts a new page if the page would overflow with it, as before.
    function paginate() {
      const docEl = document.getElementById('document');
      const source = document.getElementById('script-content');
      const blocks = buildBlocks(source);

      docEl.innerHTML = '';

      // 1. measure: every normal block in one page that grows with its content
      const probe = createPage();
      probe.style.height = 'auto';
      probe.style.visibility = 'hidden';
      probe.style.position = 'absolute';
      docEl.appendChild(probe);
      const placed = new Map(); // block -> its clones in the probe
      for (const block of blocks) {
        if (block.type === 'block') {
          const clones = block.nodes.map(node => node.cloneNode(true));
          clones.forEach(clone => probe.appendChild(clone));
          placed.set(block, clones);
        }
      }
      const probeStyle = getComputedStyle(probe);
      const available = probe.clientHeight === 0 ? 0 : pageContentHeight(probeStyle);
      const extent = new Map(); // block -> { top: margin box top, bottom: border box bottom (+ last margin) }
      for (const [block, clones] of placed) {
        const first = clones[0];
        const last = clones[clones.length - 1];
        extent.set(block, {
          top: first.getBoundingClientRect().top - parseFloat(getComputedStyle(first).marginTop || '0'),
          bottom: last.getBoundingClientRect().bottom + parseFloat(getComputedStyle(last).marginBottom || '0')
        });
      }
      docEl.removeChild(probe);

      // 2. fill the pages; only writes from here on
      let currentPage = null;
      let pageTop = 0; // where the content of the current page begins in the probe

      function ensurePage(extraClass) {
        if (!currentPage) {
          currentPage = createPage(extraClass);
          docEl.appendChild(currentPage);
        }
      }

      for (const block of blocks) {
        if (block.type === 'standalone' && block.pageClass === 'characterpage') {
          paginateCharacters(block.nodes[0], docEl);
          currentPage = null; // reset for next normal page
          continue;
        }

        if (block.type === 'standalone') {
          // Title page or character page: forced standalone page
          const page = createPage(block.pageClass);

          // Clone children of the container
          const src = block.nodes[0];
          Array.from(src.childNodes).forEach(node => {
            page.appendChild(node.cloneNode(true));
          });

          docEl.appendChild(page);
          currentPage = null; // reset for next normal page
          continue;
        }

        if (block.type === 'pagebreak') {
          // the marker stays at the end of its page (it has no height), so an editor still finds the element
          // of its line; what follows starts a new page
          ensurePage();
          currentPage.appendChild(block.nodes[0].cloneNode(true));
          currentPage = null;
          continue;
        }

        const { top, bottom } = extent.get(block);
        if (currentPage && bottom - pageTop > available) {
          currentPage = null; // does not fit: the whole block goes to a new page
        }
        if (!currentPage) {
          ensurePage();
          pageTop = top;
        }
        block.nodes.forEach(node => currentPage.appendChild(node.cloneNode(true)));
      }

      source.style.display = 'none';
      addPageNumbers();
    }

    /** Height a page has for its content: its height without the paddings. */
    function pageContentHeight(style) {
      const page = createPage();
      page.style.visibility = 'hidden';
      page.style.position = 'absolute';
      document.getElementById('document').appendChild(page);
      const height = page.clientHeight - parseFloat(style.paddingTop) - parseFloat(style.paddingBottom);
      page.remove();
      return height;
    }

    window.addEventListener('load', paginate);
    window.addEventListener('resize', () => {
      const docEl = document.getElementById('document');
      const source = document.getElementById('script-content');
      docEl.innerHTML = '';
      source.style.display = ''; // make sure source is visible for measurement/cloning
      paginate();
    });