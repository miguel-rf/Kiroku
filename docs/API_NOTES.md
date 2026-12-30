# MangaUpdates API notes

Last verified: 2026-12-30

## Sources

Primary contract: repository openapi.json, OpenAPI 3.0.0, API version 1.0.0,
SHA-256 3e578e52fcb11d276aca3243b14821fdac256ea55511ec39d5a54d5e8377affb. It was
converted on 2026-12-23 from the openapi.yaml published at
https://api.mangaupdates.com/, whose introduction also holds the acceptable use
policy quoted below.

Statements marked "observed" come from read-only public requests made one at a
time: about 40 on 2026-12-22 and 2026-12-23, and about 25 on 2026-12-30. They
describe what the server did then and are not part of the contract. Nobody has made
a request with an account for these notes. What they say about answers for a member
comes from the contract, from the owner's use of the app, or from other open source
clients.

Context7 is intentionally not an API-contract source for this document.

## Implementation checkpoint

Every operation Kiroku uses:

| Use | Method and path | Account |
| --- | --- | --- |
| Search, rankings, browsing | POST /series/search | sent along if there is one |
| Tag suggestions | POST /categories/findByPrefix | no |
| Series details | GET /series/{id} | no |
| Official publishers | GET /series/{id}/groups | no |
| Votes per score | GET /series/{id}/ratingrainbow | no, but see below |
| Release history | POST /releases/search | no, but see below |
| New chapters of followed series | GET /releases/days | no |
| New releases page | GET /releases/days | sent along if there is one |
| Reviews | POST /reviews/search, GET /reviews/{id} | no |
| Comments | POST /series/{id}/comments/search | no |
| Author's series | POST /authors/{id}/series | no |
| Publisher and its series | GET /publishers/{id}, GET /publishers/{id}/series | no |
| Sign in | PUT /account/login | password |
| Reading lists | GET /lists, POST /lists/{id}/search, GET /lists/series/{id} | token |
| Changes of what is on a list | POST /lists/series, /lists/series/update, /lists/series/delete | token |
| Changes of a list itself | POST /lists, GET, PATCH, DELETE /lists/{id} | token |
| Import by title | POST /lists/{id}/series/bulk | token |
| Own rating | GET, PUT, DELETE /series/{id}/rating | token |

The contract declares bearer security for /releases/search and
/series/{id}/ratingrainbow. Observed: both answer without a token. If that ever
changes, the affected screen says that signing in is needed and everything else
keeps working.

## Acceptable use

The policy in the contract asks every client to:

- name itself and a way to reach its developer in the User-Agent. Kiroku sends
  `Kiroku/<version> (+https://github.com/miguel-rf/Kiroku)` with API requests
  and with cover downloads;
- stay within about two searches per second per client (series, releases, and
  forum searches count). Kiroku leaves 500 ms between searches, tag suggestions,
  and release lists;
- wait after 429 and 503 for as long as Retry-After says, or a few seconds
  without it. Kiroku holds back all requests for that time. A wait of more than
  ten seconds is shown as an error instead of a frozen screen;
- credit MangaUpdates and link back where possible.

It forbids bulk copying, training AI models, collecting or republishing members'
personal information, automating votes or mass account actions, and sharing login
tokens. For that reason Kiroku does not read who wrote a review or a comment, limits
an import to 100 titles that the user pasted, and never sends a change the user did
not make.

## Authentication

Requests for a member carry `Authorization: Bearer <token>`.

PUT /account/login takes exactly username and password. The contract types the
answer as ApiResponseV1, whose `context` is an open object, and does not name the
field that holds the token. The open source client
[Mihon](https://github.com/mihonapp/mihon) reads `context.session_token` (text)
and `context.uid` (number), checked in its source on 2026-12-23. Kiroku reads
`context.session_token`. **This is the one place where Kiroku relies on a source
other than the contract.** It worked with a real account on 2026-12-24. A missing
field is reported as an unreadable answer and leaves the user signed out.

MangaUpdates staff explain in the
[API forum topic](https://www.mangaupdates.com/topic/4sw0ahm/mangaupdates-api-comments-suggestions-bugs)
that an account has one session, so signing out through the API also signs the
user out of the website. Kiroku therefore never calls POST /account/logout; it
only forgets its own copy. GET /account/refresh is described for cookies and is
not used. No expiry is documented: a 401 ends the session on this device.

PUT /series/{id}/rating documents 401 for a missing role as well. Such an answer
does not end the session.

### Public answers that say more to a member

A search and the list of new releases need no account. When somebody is signed in,
Kiroku sends the session along, because `metadata.user_list` then says on which list
a series is and how far it was read.

- Without a session, and with one that has ended or was made up, both answer the same
  way: status 200, and a `user_list` whose `list_type`, `list_icon`, `status.volume`,
  and `status.chapter` are null (observed). These requests can therefore not fail
  because of an ended session.
- The contract describes `user_list` as the same object that a list holds, with
  `list_id` and `status`. A [fork of Dantotsu](https://github.com/Sloweneuh/dantotsu)
  reads both from a search. Kiroku reads them piece by piece in the mapper and takes
  everything else for "on no list", so an unexpected form cannot break a search.
- The background check for new chapters sends no session.

## Series search and browsing

- `search` must be left out when browsing. Observed: an empty text is a 400.
- `orderby` directions, observed: rating, list_reading and month1_pos best
  first; year and date_added newest first; title A to Z.
- `genre` and `category` (the tags) take several values, and a result has to
  match all of them. `exclude_genre` leaves out any match.
- `pubname` matches the name of a magazine, not of a publisher.
- `year` is text in requests.
- Observed: `total_hits` stops at 10,000, `perpage` of 25 and 50 is honoured,
  smaller values become 25, and `latest_chapter` is never part of a search
  result although the contract lists it.

Adult, Hentai, and Smut are excluded from every request until the user turns
adult titles on. Lolicon and Shotacon are always excluded. The answer is checked
again on the device.

POST /categories/findByPrefix takes `{"category": "time tr"}` and answers with a
list of objects that each hold a `category`.

## Series details

Used besides the basic fields: `rank` (position, old_position, and how many
members keep the series on each list), `anime` (free text for start and end),
`related_series`, `recommendations`, and `publications` (magazines).

- `recommendations` holds members' votes, but no genres. An adult title can
  therefore appear there by name until it was opened once. On pages with an
  Ecchi, Mature, or adult genre its cover is left out.
- `category_recommendations` is computed from tags. Observed: it listed explicit
  titles for a general series, so it is not used.
- Descriptions, status, anime notes, and publisher notes can contain Markdown.

GET /series/{id}/groups lists every group with `active`, `official_publisher`,
and `social.site`. Only active official publishers with a site are shown. The
endpoint documents 503 with Retry-After.

## Releases

GET /releases/days returns every release of two days per page. Page 1 holds today
and yesterday in Pacific time.

- Observed: a page is about 40 to 80 KB compressed and held 363 releases on
  2026-12-30. Identifiers grow with the time a release was added.
- `total_hits` and `per_page` count days here, not releases (observed: 9,144 and 2).
- `metadata.series` holds the identifier and the title, but no cover and no genres.
  The rows of the new releases page look both up as those of a reading list do. A
  hidden title can therefore show by name for a moment, but never with its cover.
- `metadata.series.series_id` needs `include_metadata=true`. It was missing for
  about 6% of the releases. Titles are no substitute: 45% of them differ from
  the title of the series.
- About 11% of the releases were added a day or more after their date, and 0.3%
  two days or more. The check therefore reads the newest known day again. A
  release added later than that is not found.
- `volume` and `chapter` are text such as "19c", "11 (end)", or "257-258".
  `release_date` is a day such as 2026-12-20.

POST /releases/search with `search_type` "series" and the series identifier as
the `search` text returns the releases of one series, newest first.

## Authors, publishers, reviews, and scores

- POST /authors/{id}/series accepts `{"orderby": "year"}` and names the genres of
  each series.
- GET /publishers/{id}/series answers with the whole list at once, without
  genres. Observed: 13,173 series and 844 KB compressed for Shueisha. Lists of
  more than 1,500 series are loaded only when the user asks.
- In both lists `year` is a number, or empty text when it is unknown, although
  the contract declares text.
- Review scores go up to 5, ratings up to 10.
- POST /series/{id}/comments/search takes `method` ("useful" or "time_added"), `page`,
  and `perpage`. The answer holds the whole texts. Observed: they are 11 to 11,205
  characters long, `useful` is votes for a comment minus votes against it and ranged
  from -171 to +52, and `metadata.author_series_rating` is null for many.
- Members mark a spoiler in their Markdown with a line that begins with `>!`. It goes
  on in the lines directly below that begin with `>`. Nothing marks its end. Observed
  in comments and in reviews.

## Reading lists

- The five standard lists are numbered from 0 (Reading) to 4 (On hold), as Mihon
  uses them. Zero is a valid identifier. `custom` marks the lists that a member made.
  The contract describes deleting for those alone. Kiroku offers renaming and deleting
  only for them.
- The order of a list is one of its `options` and applies to the website as well. The
  contract does not say what happens to options that a PATCH leaves out, and another
  one decides who can see the list. Kiroku therefore reads the list first and sends
  all options back with the new order.
- A new list is sent with `public` false. The answer does not say which number it got.
- POST /lists/{id}/search takes `search` for titles.
- POST /lists/{id}/search sends no covers, although the contract lists `image`. The
  owner saw this with a real account on 2026-12-24. An open source client,
  [a fork of Dantotsu](https://github.com/Sloweneuh/dantotsu), notes the same after
  looking at a live answer. It finds only `bayesian_rating`, `latest_chapter`, and
  `last_updated` there, so genres do not come either. Kiroku takes both from
  GET /series/{id}: once per series, for the rows on the screen, and at most three at
  the same time.
- `latest_chapter` can be lower than the chapter that a member has read.
- GET /lists/series/{id} answers 404 while the series is on no list. The contract
  does not say at which chapter a series starts, so Kiroku reads the entry again
  after adding one.
- Kiroku sends absolute chapter numbers. Increments exist, but a repeated request
  would count twice.
- Every change documents 412 as a "five second update delay". Kiroku leaves five
  seconds between changes and repeats a change once after a 412.
- The bulk import answers 200 when titles were "(partially) added". The shape of
  a per-title result is not documented, so the app asks the user to look through
  the list.

## Nullability and inconsistencies

Most schema properties are not marked required, and live answers contain null
where the contract declares a plain value. DTOs therefore allow null almost
everywhere, and mapping checks what is needed: a positive identifier and a
non-blank title. Unusable rows are left out, and an answer without any usable row
is an error. Type values stay text, so a new server value does not break reading.

## Errors

ApiResponseV1 requires `status` and `reason`, with an optional `context`. Kiroku
maps the status code: 400 validation, 401 authentication, 403 permission, 404 not
found, 408 timeout, 412 and 429 rate limited, 5xx server. Host lookup failures and
refused connections map to offline, and socket or call timeouts to timeout.

## Unknowns requiring confirmation

- The login answer: the name of the token field and how long a token lasts.
- `user_list` in a search and in new releases for a member who is signed in.
- Making, sorting, renaming, and deleting a list. Members report in the forum that some
  kinds of lists cannot be sorted by everything. Kiroku then shows the error and keeps
  the order.
- What happens to the series on a list that is deleted. The app warns that they can be
  lost.
- What the bulk import reports for titles it does not recognise.
- Whether /releases/search and /series/{id}/ratingrainbow stay public.
- Cache validators or freshness headers. None are documented.
