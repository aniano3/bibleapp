package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Parser
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

data class RssSyncResult(
    val feedsChecked: Int,
    val newArticles: Int,
    val errors: List<String> = emptyList()
)

/**
 * Lädt RSS 2.0 & Atom-Feeds über OkHttp, parst mit Jsoup, extrahiert optional
 * den Haupttext (<article>/<main>) und speichert sauberes Markdown offline in Room.
 */
class RssSyncManager(
    private val rssDao: RssDao
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun syncAllEnabled(): RssSyncResult = withContext(Dispatchers.IO) {
        val feeds = rssDao.getAllFeeds().filter { it.isEnabled }
        var totalNew = 0
        val errors = mutableListOf<String>()
        for (feed in feeds) {
            runCatching { syncFeed(feed) }
                .onSuccess { totalNew += it }
                .onFailure { t ->
                    Log.w("RssSyncManager", "Feed failed: ${feed.url}", t)
                    errors += "${feed.title}: ${t.message ?: "Fehler"}"
                }
        }
        RssSyncResult(feedsChecked = feeds.size, newArticles = totalNew, errors = errors)
    }

    suspend fun syncFeed(feed: RssFeedEntity): Int = withContext(Dispatchers.IO) {
        val xml = fetchText(feed.url) ?: return@withContext 0
        val existingUrls = rssDao.getArticleUrlsForFeed(feed.id).toHashSet()
        val parsed = parseFeedXml(feed, xml, existingUrls)
        val inserted = if (parsed.isNotEmpty()) {
            rssDao.insertArticlesIgnore(parsed).count { it != -1L }
        } else 0
        rssDao.updateFeedLastFetched(feed.id, System.currentTimeMillis())
        inserted
    }

    suspend fun discoverFeedTitle(url: String): String = withContext(Dispatchers.IO) {
        val xml = fetchText(url) ?: return@withContext url
        val doc = Jsoup.parse(xml, url, Parser.xmlParser())
        val title = doc.selectFirst("channel > title, feed > title")?.text()?.trim().orEmpty()
        title.ifBlank { url }
    }

    private fun fetchText(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SanctuaryOfflineReader/1.0")
            .build()
        return runCatching {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private fun parseFeedXml(
        feed: RssFeedEntity,
        xml: String,
        existingUrls: Set<String>
    ): List<RssArticleEntity> {
        val doc = Jsoup.parse(xml, feed.url, Parser.xmlParser())
        val rssItems = doc.select("item")
        val out = mutableListOf<RssArticleEntity>()

        if (rssItems.isNotEmpty()) {
            for (item in rssItems) {
                val link = item.selectFirst("link")?.text()?.trim().orEmpty()
                    .ifBlank { item.selectFirst("guid")?.text()?.trim().orEmpty() }
                if (link.isBlank() || link in existingUrls) continue
                val title = item.selectFirst("title")?.text()?.trim().orEmpty().ifBlank { "Ohne Titel" }
                val author = item.selectFirst("author, dc|creator")?.text()?.trim().orEmpty()
                val pubDate = parseDate(item.selectFirst("pubDate")?.text()?.trim().orEmpty())
                val rawHtml = item.selectFirst("content|encoded")?.text()
                    ?: item.selectFirst("description")?.text().orEmpty()
                val imageUrl = item.selectFirst("enclosure[type^=image]")?.attr("url")?.takeIf { it.isNotBlank() }
                    ?: item.selectFirst("media|content[medium=image], media|thumbnail")?.attr("url")?.takeIf { it.isNotBlank() }

                val md = buildArticleMarkdown(rawHtml, link)
                val summary = Jsoup.parse(rawHtml).text().trim().take(200)
                out += RssArticleEntity(
                    id = UUID.randomUUID().toString(),
                    feedId = feed.id,
                    title = title,
                    author = author,
                    url = link,
                    publishedAt = pubDate,
                    markdownContent = md,
                    summary = summary,
                    isRead = false,
                    isSavedOffline = true,
                    imageUrl = imageUrl
                )
            }
        } else {
            val entries = doc.select("entry")
            for (entry in entries) {
                val link = entry.selectFirst("link[rel=alternate]")?.attr("href")?.trim()
                    ?: entry.selectFirst("link")?.attr("href")?.trim()
                    ?: entry.selectFirst("id")?.text()?.trim().orEmpty()
                if (link.isBlank() || link in existingUrls) continue
                val title = entry.selectFirst("title")?.text()?.trim().orEmpty().ifBlank { "Ohne Titel" }
                val author = entry.selectFirst("author > name")?.text()?.trim().orEmpty()
                val pubDate = parseDate(
                    entry.selectFirst("published")?.text()?.trim()
                        ?: entry.selectFirst("updated")?.text()?.trim().orEmpty()
                )
                val rawHtml = entry.selectFirst("content")?.text()
                    ?: entry.selectFirst("summary")?.text().orEmpty()

                val md = buildArticleMarkdown(rawHtml, link)
                val summary = Jsoup.parse(rawHtml).text().trim().take(200)
                out += RssArticleEntity(
                    id = UUID.randomUUID().toString(),
                    feedId = feed.id,
                    title = title,
                    author = author,
                    url = link,
                    publishedAt = pubDate,
                    markdownContent = md,
                    summary = summary,
                    isRead = false,
                    isSavedOffline = true,
                    imageUrl = null
                )
            }
        }
        return out
    }

    private fun buildArticleMarkdown(rawHtml: String, url: String): String {
        val initial = htmlToMarkdown(rawHtml)
        if (initial.length >= 350 || !url.startsWith("http")) return initial
        val pageHtml = fetchText(url) ?: return initial
        val pageDoc = Jsoup.parse(pageHtml, url)
        pageDoc.select("script, style, nav, header, footer, aside, form, noscript").remove()
        val main = pageDoc.selectFirst("article")
            ?: pageDoc.selectFirst("main")
            ?: pageDoc.body()
        val extracted = htmlToMarkdown(main?.html().orEmpty())
        return if (extracted.length > initial.length + 120) extracted else initial
    }

    private fun parseDate(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd"
        )
        for (p in patterns) {
            runCatching {
                val fmt = SimpleDateFormat(p, Locale.ENGLISH)
                val d = fmt.parse(raw)
                if (d != null) return d.time
            }
        }
        return System.currentTimeMillis()
    }

    companion object {
        fun htmlToMarkdown(html: String): String {
            if (html.isBlank()) return ""
            val doc = Jsoup.parseBodyFragment(html)
            doc.select("script, style, noscript").remove()
            val sb = StringBuilder()
            renderNode(doc.body(), sb)
            return sb.toString()
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }

        private fun renderNode(node: Node, sb: StringBuilder) {
            when (node) {
                is TextNode -> {
                    val t = node.text()
                    if (t.isNotBlank()) sb.append(t)
                }
                is Element -> {
                    when (node.tagName().lowercase(Locale.ROOT)) {
                        "h1" -> { sb.append("\n\n# "); renderChildren(node, sb); sb.append("\n\n") }
                        "h2" -> { sb.append("\n\n## "); renderChildren(node, sb); sb.append("\n\n") }
                        "h3" -> { sb.append("\n\n### "); renderChildren(node, sb); sb.append("\n\n") }
                        "h4", "h5", "h6" -> { sb.append("\n\n#### "); renderChildren(node, sb); sb.append("\n\n") }
                        "p" -> { sb.append("\n\n"); renderChildren(node, sb); sb.append("\n\n") }
                        "br" -> sb.append("\n")
                        "hr" -> sb.append("\n\n---\n\n")
                        "blockquote" -> {
                            val inner = StringBuilder()
                            renderChildren(node, inner)
                            val quoted = inner.toString().trim().lines().joinToString("\n") { "> $it" }
                            sb.append("\n\n").append(quoted).append("\n\n")
                        }
                        "ul" -> {
                            sb.append("\n\n")
                            node.children().filter { it.tagName().equals("li", true) }.forEach { li ->
                                sb.append("- "); renderChildren(li, sb); sb.append("\n")
                            }
                            sb.append("\n")
                        }
                        "ol" -> {
                            sb.append("\n\n")
                            node.children().filter { it.tagName().equals("li", true) }.forEachIndexed { i, li ->
                                sb.append("${i + 1}. "); renderChildren(li, sb); sb.append("\n")
                            }
                            sb.append("\n")
                        }
                        "strong", "b" -> { sb.append("**"); renderChildren(node, sb); sb.append("**") }
                        "em", "i" -> { sb.append("*"); renderChildren(node, sb); sb.append("*") }
                        "code" -> { sb.append("`").append(node.text()).append("`") }
                        "pre" -> { sb.append("\n\n```\n").append(node.text().trim()).append("\n```\n\n") }
                        "a" -> {
                            val href = node.attr("abs:href").ifBlank { node.attr("href") }
                            val text = node.text().trim()
                            if (href.isNotBlank() && text.isNotBlank()) {
                                sb.append("[").append(text).append("](").append(href).append(")")
                            } else {
                                renderChildren(node, sb)
                            }
                        }
                        else -> renderChildren(node, sb)
                    }
                }
            }
        }

        private fun renderChildren(el: Element, sb: StringBuilder) {
            for (child in el.childNodes()) renderNode(child, sb)
        }
    }
}
