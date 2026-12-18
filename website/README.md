# saxon-util docs site

Built with [Docusaurus](https://docusaurus.io/). Needs Node 20 or newer.

```bash
npm install      # first time only
npm start        # live preview at http://localhost:3000/saxon-util/
npm run build    # production build; fails on broken links
npm run serve    # serve the production build (search only works here)
```

Pages are the Markdown files in `docs/`. Add new ones to `sidebars.ts`.

The **API** link in the navbar opens the Javadoc. Generate it from the repo root with
`./gradlew docsApi`, which writes to `static/api` (ignored by git). Restart `npm start` afterwards.

## Publishing

`.github/workflows/docs.yml` builds the site and deploys it to GitHub Pages. It runs on
every push to `alpha-docs`. Before the first run, set **Settings > Pages > Source** to
**GitHub Actions**, and allow `alpha-docs` to deploy under
**Settings > Environments > github-pages**.
