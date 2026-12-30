# Manga source repositories

A repository is one JSON file at a web address. In the app: **Manga library > Sources > Add a repository address**, then **Install**.

A source is data only: addresses and CSS selectors. The app loads the page like a browser and reads it with these selectors. No code from the repository is run.
Mihon extensions are a separate thing, added under **Sources > Mihon extensions** with the repository's own link. They do run code, inside an isolated process (no permissions, no network, none of Capri's files) whose only way out is a checked gate to the public web.

Only describe sites whose content you have the right to read (your own server, public-domain or openly licensed comics, publishers that allow it).

```json
{
  "name": "My sources",
  "sources": [
    {
      "id": "my-comics",
      "name": "My comics",
      "lang": "en",
      "base": "https://comics.example.org",
      "search": "/search?q={q}",
      "item": ".result",
      "itemTitle": "h3",
      "itemCover": "img",
      "seriesTitle": "h1",
      "seriesCover": ".cover img",
      "chapter": "ul.chapters a",
      "page": ".reader img"
    }
  ]
}
```

| Field | Needed | Meaning |
|---|---|---|
| `id` | yes | short, letters, digits, `-` `_` |
| `base` | yes | the site address |
| `search` | yes | path starting with `/` (or a full address on the same site); `{q}` is the query |
| `item` | yes | one search result (a link, or a box holding one) |
| `chapter` | yes | the chapter links on a series page |
| `page` | yes | the page pictures on a chapter page |
| `itemTitle`, `itemCover`, `seriesTitle`, `seriesCover` | no | guessed when missing |
