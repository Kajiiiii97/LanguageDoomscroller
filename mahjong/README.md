# Singapore mahjong scorer

Web page that reads a photo of a winning hand, counts tai and shows what each player pays.

- `score.js`: tai and payment logic, no dependencies. `node mahjong/test.js` runs the tests.
- `index.html`: the page. Photo scanning uses the `sample` capability (with images) of a claude.ai artifact,
  so it only works there. Opened as a local file, tiles are tapped in by hand.
