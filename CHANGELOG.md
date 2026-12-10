This document record significant changes to the project

## 2.0.0 2026-12-10

- move to version 3 of the Figshare API: `/v3` base path, `/account/items` instead of `/account/articles`, `/licences` instead of `/licenses`
- an item is created with `item_type_id` 3 (dataset) and its metadata under `fields`; `ArticlePost.tags` are sent as `keywords`, `ArticlePost.license` as `licence.id`
- `Author` is now a person with `firstName` and `lastName`; Figshare no longer accepts a single `name`; `new Author(firstName, lastName)` throws `IllegalArgumentException` when the last name is blank, because Figshare requires one
- `ArticlePost.references` is removed; Figshare rejects it
- `ArticlePresenter` reads item metadata from `fields`; related materials are sent and read as `fields.related_materials` and moved to `ArticlePresenter.Fields`
- every 4xx or 5xx response now throws an `HttpStatusCodeException` whose message is Figshare's own error message. Before, only a 403 threw: other errors were logged, `createArticle` and `createFile` returned a `Location` without a URL, and `deleteArticle` and `deleteFile` returned false
- `publishArticle` still returns a 4xx as a `FigshareError`, now with Figshare's `message` and `code`; a 401, a 403 or a 5xx is thrown. File upload calls (`FileOperations`) keep Spring's default error handling, and a failed part upload is still only logged
- `PrivateArticleLink.getWeblink()` uses Figshare's `html_location` when present

## 1.1.0 2026-12-05
- `ArticlePost` can carry related materials (`RelatedMaterial`: identifier, identifier type, relation, title), sent to Figshare as `related_materials`; left out when empty (RSDEV-2004)
- `ArticlePresenter` reads related materials back from an article (RSDEV-2004)

## 1.0.0 2026-07-28
- Spring 6 / Hibernate 6 / Jakarta migration (RSDEV-444)
- Upgrade to rspace-parent 3.0.0

## 0.7.1 2026-04-27

- fix `IOException: stream is closed` on POST requests by adding `Content-Type: application/json` header
- fix response body re-read after error handling by using `BufferingClientHttpRequestFactory` to buffer the body so both `LoggingResponseErrorHandler` and `RestTemplate` can read it safely; limit buffering to metadata calls to avoid duplicating large file uploads in memory

## 0.7.0 2026-01-19

- update Account model class, following Figshare API changes (Account.active prop type int -> boolean)
- switch to using parent pom from rspace-parent project (updates many dependencies)   

## 0.6.0 2024-01-12

- remove `FigshareCategory.UNCATEGORIZED` static example category, as there is no such category in latest Figshare API.
  For testing, use newly added `FigshareCategory.SOFTWARE_TESTING`
- `ArticlePost.categories` property is now a `List<Long>`, rather than `List<Integer>`
- switch to using parent pom from rspace-os-parent project (which updates many dependencies)
- compile with java 17

## 0.5.0 2022-06-08

- add public/private URLs to ArticleLink

## 0.4.1 2022-03-01

- bump dependency versions. Spring 5.2 -> 5.3.16

## 0.4.0 2022-01-11

- enable static lists of licenses and categories
- add some IgnoreUnknownProperty annotations for resilience

## 0.3.2 
- add 'warnings' attribute to locations model
