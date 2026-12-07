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

        const label = document.createElement('div');
        label.className = 'page-number';
        label.textContent = num++;
        page.appendChild(label);
      });
    }

    function paginate() {
      const docEl = document.getElementById('document');
      const source = document.getElementById('script-content');
      const blocks = buildBlocks(source);

      docEl.innerHTML = '';

      let currentPage = null;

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

        ensurePage();

        // Prepare fragment for this block
        const frag = document.createDocumentFragment();
        block.nodes.forEach(node => frag.appendChild(node.cloneNode(true)));

        // Tentatively append
        currentPage.appendChild(frag);

        // If it overflows, move whole block to a new page
        if (currentPage.scrollHeight > currentPage.clientHeight) {
          // Remove just-added nodes
          for (let k = 0; k < block.nodes.length; k++) {
            currentPage.removeChild(currentPage.lastChild);
          }

          // New page
          currentPage = createPage();
          docEl.appendChild(currentPage);

          // Re-append full block here
          block.nodes.forEach(node => {
            currentPage.appendChild(node.cloneNode(true));
          });
        }
      }

      source.style.display = 'none';
      addPageNumbers();
    }

    window.addEventListener('load', paginate);
    window.addEventListener('resize', () => {
      const docEl = document.getElementById('document');
      const source = document.getElementById('script-content');
      docEl.innerHTML = '';
      source.style.display = ''; // make sure source is visible for measurement/cloning
      paginate();
    });