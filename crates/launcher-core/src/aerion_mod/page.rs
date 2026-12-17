//! A project's page (Modrinth's Markdown, often with HTML in it) as blocks the game can draw:
//! headings, paragraphs and list items made of runs of text (bold, italic, a link) and pictures.
//! The game has no browser: everything else (tables, details, scripts, styles) becomes plain text
//! or goes away.

use std::sync::LazyLock;

use pulldown_cmark::{Event, HeadingLevel, Options, Parser, Tag, TagEnd};
use regex::Regex;
use serde::Serialize;

/// At most this many blocks and pictures: a page is for reading, not a whole wiki.
const MAX_BLOCKS: usize = 300;
pub const MAX_PICTURES: usize = 40;

#[derive(Debug, Clone, PartialEq, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Run {
    /// Text, or empty for a picture.
    #[serde(skip_serializing_if = "String::is_empty")]
    pub t: String,
    #[serde(skip_serializing_if = "std::ops::Not::not")]
    pub b: bool,
    #[serde(skip_serializing_if = "std::ops::Not::not")]
    pub i: bool,
    /// Where a click goes (http/https only).
    #[serde(skip_serializing_if = "Option::is_none")]
    pub l: Option<String>,
    /// A picture's address (replaced by the launcher with the file it made of it).
    #[serde(skip_serializing_if = "Option::is_none")]
    pub img: Option<String>,
    /// The size the page asks for, in pixels (0: the picture's own).
    #[serde(skip_serializing_if = "is_zero")]
    pub w: u32,
    #[serde(skip_serializing_if = "is_zero")]
    pub h: u32,
}

fn is_zero(v: &u32) -> bool {
    *v == 0
}

#[derive(Debug, Clone, PartialEq, Serialize)]
pub struct Block {
    /// `h` heading, `p` paragraph, `li` list item, `q` quote, `code`, `hr`.
    pub k: &'static str,
    /// Heading level (1–6), or how deep a list item is (1 = top).
    #[serde(skip_serializing_if = "is_zero")]
    pub n: u32,
    /// A list item's mark: `•` or `3.`.
    #[serde(skip_serializing_if = "String::is_empty")]
    pub m: String,
    #[serde(skip_serializing_if = "std::ops::Not::not")]
    pub center: bool,
    pub r: Vec<Run>,
}

#[derive(Default)]
struct Builder {
    blocks: Vec<Block>,
    cur: Option<Block>,
    bold: u32,
    italic: u32,
    links: Vec<Option<String>>,
    /// Open lists: the next number of an ordered one.
    lists: Vec<Option<u64>>,
    quote: u32,
    center: u32,
    code: bool,
    /// Inside `<style>`, `<script>`, `<summary>`'s marker and such: text that isn't shown.
    hidden: u32,
}

static TOKEN: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"(?s)<!--.*?-->|<[^>]*>|[^<]+").unwrap());
static TAG_NAME: LazyLock<Regex> =
    LazyLock::new(|| Regex::new(r"^<\s*(/?)\s*([a-zA-Z0-9]+)").unwrap());
static ATTR: LazyLock<Regex> = LazyLock::new(|| {
    Regex::new(r#"([a-zA-Z-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))"#).unwrap()
});

fn attr(tag: &str, name: &str) -> Option<String> {
    ATTR.captures_iter(tag)
        .find(|c| c[1].eq_ignore_ascii_case(name))
        .and_then(|c| c.get(2).or(c.get(3)).or(c.get(4)))
        .map(|m| unescape(m.as_str()))
}

fn unescape(s: &str) -> String {
    s.replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}

/// A web address the game may open or fetch: http(s) only.
fn web(url: &str) -> Option<String> {
    let url = url.trim();
    (url.starts_with("https://") || url.starts_with("http://")).then(|| url.to_owned())
}

/// A pixel size from `width="300"` (not percentages).
fn pixels(v: Option<String>) -> u32 {
    v.and_then(|v| v.trim().trim_end_matches("px").parse::<u32>().ok())
        .filter(|&v| v <= 4000)
        .unwrap_or(0)
}

impl Builder {
    fn start(&mut self, k: &'static str, n: u32) {
        self.end();
        let k = if k == "p" && self.quote > 0 { "q" } else { k };
        self.cur = Some(Block {
            k,
            n,
            m: String::new(),
            center: self.center > 0,
            r: Vec::new(),
        });
    }

    fn end(&mut self) {
        if let Some(mut b) = self.cur.take() {
            // Spaces at the edges of a block and between two runs of space mean nothing.
            while b
                .r
                .last()
                .is_some_and(|r| r.img.is_none() && r.t.trim().is_empty())
            {
                b.r.pop();
            }
            while b
                .r
                .first()
                .is_some_and(|r| r.img.is_none() && r.t.trim().is_empty())
            {
                b.r.remove(0);
            }
            if let Some(first) = b.r.first_mut().filter(|r| r.img.is_none()) {
                first.t = first.t.trim_start().to_owned();
            }
            if let Some(last) = b.r.last_mut().filter(|r| r.img.is_none()) {
                last.t = last.t.trim_end().to_owned();
            }
            if (!b.r.is_empty() || b.k == "hr") && self.blocks.len() < MAX_BLOCKS {
                self.blocks.push(b);
            }
        }
    }

    fn block(&mut self) -> &mut Block {
        if self.cur.is_none() {
            self.start("p", 0);
        }
        self.cur.as_mut().expect("just made")
    }

    fn text(&mut self, t: &str) {
        if self.hidden > 0 || t.is_empty() {
            return;
        }
        let code = self.code;
        let t = if code { t.to_owned() } else { squeeze(t) };
        let (b, i, l) = (
            self.bold > 0,
            self.italic > 0,
            self.links.iter().rev().flatten().next().cloned(),
        );
        let block = self.block();
        if let Some(last) = block.r.last_mut()
            && last.img.is_none()
            && last.b == b
            && last.i == i
            && last.l == l
        {
            last.t.push_str(&t);
            return;
        }
        block.r.push(Run {
            t,
            b,
            i,
            l,
            img: None,
            w: 0,
            h: 0,
        });
    }

    fn picture(&mut self, src: &str, alt: String, w: u32, h: u32) {
        if self.hidden > 0 {
            return;
        }
        let link = self.links.iter().rev().flatten().next().cloned();
        let Some(src) = web(src) else {
            if !alt.trim().is_empty() {
                self.text(&alt);
            }
            return;
        };
        self.block().r.push(Run {
            t: String::new(),
            b: false,
            i: false,
            l: link,
            img: Some(src),
            w,
            h,
        });
        // Kept for a picture the launcher can't make: its words instead.
        if !alt.is_empty() {
            self.block().r.last_mut().expect("just pushed").t = alt;
        }
    }

    fn item(&mut self) {
        let depth = self.lists.len().max(1) as u32;
        let mark = match self.lists.last_mut() {
            Some(Some(n)) => {
                *n += 1;
                format!("{}.", *n - 1)
            }
            _ => "•".to_owned(),
        };
        self.start("li", depth);
        self.cur.as_mut().expect("just made").m = mark;
    }

    /// One piece of HTML: a tag or text between tags.
    fn html(&mut self, chunk: &str) {
        for token in TOKEN.find_iter(chunk).map(|m| m.as_str()) {
            if token.starts_with("<!--") {
                continue;
            }
            let Some(c) = TAG_NAME.captures(token).filter(|_| token.starts_with('<')) else {
                self.text(&unescape(token));
                continue;
            };
            let closing = &c[1] == "/";
            let name = c[2].to_ascii_lowercase();
            match (name.as_str(), closing) {
                ("br", _) => self.text("\n"),
                ("p" | "div", false) => {
                    let centered =
                        attr(token, "align").is_some_and(|a| a.eq_ignore_ascii_case("center"));
                    self.start("p", 0);
                    if centered {
                        self.cur.as_mut().expect("just made").center = true;
                    }
                }
                ("p" | "div" | "tr" | "pre" | "table", true) => self.end(),
                ("h1" | "h2" | "h3" | "h4" | "h5" | "h6", false) => {
                    let level = name[1..].parse().unwrap_or(2);
                    self.start("h", level);
                }
                ("h1" | "h2" | "h3" | "h4" | "h5" | "h6", true) => self.end(),
                ("b" | "strong", false) => self.bold += 1,
                ("b" | "strong", true) => self.bold = self.bold.saturating_sub(1),
                ("i" | "em", false) => self.italic += 1,
                ("i" | "em", true) => self.italic = self.italic.saturating_sub(1),
                ("a", false) => self.links.push(attr(token, "href").and_then(|h| web(&h))),
                ("a", true) => {
                    self.links.pop();
                }
                ("img", _) => {
                    let src = attr(token, "src").unwrap_or_default();
                    let alt = attr(token, "alt").unwrap_or_default();
                    self.picture(
                        &src,
                        alt,
                        pixels(attr(token, "width")),
                        pixels(attr(token, "height")),
                    );
                }
                ("ul", false) => self.lists.push(None),
                ("ol", false) => self.lists.push(Some(1)),
                ("ul" | "ol", true) => {
                    self.end();
                    self.lists.pop();
                }
                ("li", false) => self.item(),
                ("li", true) => self.end(),
                ("center", false) => {
                    self.center += 1;
                    self.start("p", 0);
                }
                ("center", true) => {
                    self.end();
                    self.center = self.center.saturating_sub(1);
                }
                ("blockquote", false) => {
                    self.quote += 1;
                    self.start("p", 0);
                }
                ("blockquote", true) => {
                    self.end();
                    self.quote = self.quote.saturating_sub(1);
                }
                ("hr", _) => {
                    self.start("hr", 0);
                    self.end();
                }
                ("td" | "th", true) => self.text(" · "),
                ("summary", true) => self.end(),
                ("summary", false) => self.start("h", 4),
                ("style" | "script" | "iframe" | "video" | "svg", false)
                    if !token.ends_with("/>") =>
                {
                    self.hidden += 1
                }
                ("style" | "script" | "iframe" | "video" | "svg", true) => {
                    self.hidden = self.hidden.saturating_sub(1)
                }
                _ => {}
            }
        }
    }
}

/// The page as blocks; pictures still name their web address.
pub fn blocks(body: &str) -> Vec<Block> {
    let mut b = Builder::default();
    let mut image: Option<(String, String)> = None;
    let opts = Options::ENABLE_TABLES | Options::ENABLE_STRIKETHROUGH;
    for event in Parser::new_ext(body, opts) {
        if let Some((_, alt)) = image.as_mut() {
            match event {
                Event::Text(t) | Event::Code(t) => alt.push_str(&t),
                Event::End(TagEnd::Image) => {
                    let (src, alt) = image.take().expect("checked");
                    b.picture(&src, alt, 0, 0);
                }
                _ => {}
            }
            continue;
        }
        match event {
            Event::Start(Tag::Paragraph) => {
                if b.cur
                    .as_ref()
                    .is_none_or(|c| c.k != "li" || !c.r.is_empty())
                {
                    b.start("p", 0);
                }
            }
            Event::End(TagEnd::Paragraph) => {
                if b.cur.as_ref().is_some_and(|c| c.k != "li") {
                    b.end();
                }
            }
            Event::Start(Tag::Heading { level, .. }) => {
                let n = match level {
                    HeadingLevel::H1 => 1,
                    HeadingLevel::H2 => 2,
                    HeadingLevel::H3 => 3,
                    HeadingLevel::H4 => 4,
                    HeadingLevel::H5 => 5,
                    HeadingLevel::H6 => 6,
                };
                b.start("h", n);
            }
            Event::End(TagEnd::Heading(_)) => b.end(),
            Event::Start(Tag::BlockQuote(_)) => {
                b.quote += 1;
                b.start("p", 0);
            }
            Event::End(TagEnd::BlockQuote(_)) => {
                b.end();
                b.quote = b.quote.saturating_sub(1);
            }
            Event::Start(Tag::CodeBlock(_)) => {
                b.start("code", 0);
                b.code = true;
            }
            Event::End(TagEnd::CodeBlock) => {
                b.code = false;
                b.end();
            }
            Event::Start(Tag::List(first)) => {
                b.end();
                b.lists.push(first);
            }
            Event::End(TagEnd::List(_)) => {
                b.end();
                b.lists.pop();
            }
            Event::Start(Tag::Item) => b.item(),
            Event::End(TagEnd::Item) => b.end(),
            Event::Start(Tag::Emphasis) => b.italic += 1,
            Event::End(TagEnd::Emphasis) => b.italic = b.italic.saturating_sub(1),
            Event::Start(Tag::Strong) => b.bold += 1,
            Event::End(TagEnd::Strong) => b.bold = b.bold.saturating_sub(1),
            Event::Start(Tag::Link { dest_url, .. }) => b.links.push(web(&dest_url)),
            Event::End(TagEnd::Link) => {
                b.links.pop();
            }
            Event::Start(Tag::Image { dest_url, .. }) => {
                image = Some((dest_url.to_string(), String::new()))
            }
            Event::Start(Tag::TableRow | Tag::TableHead) => b.start("p", 0),
            Event::End(TagEnd::TableRow | TagEnd::TableHead) => b.end(),
            Event::End(TagEnd::TableCell) => b.text(" · "),
            Event::Text(t) => b.text(&t),
            Event::Code(t) => b.text(&t),
            Event::Html(t) | Event::InlineHtml(t) => b.html(&t),
            Event::SoftBreak => b.text(" "),
            Event::HardBreak => b.text("\n"),
            Event::Rule => {
                b.start("hr", 0);
                b.end();
            }
            _ => {}
        }
    }
    b.end();
    // A table row ends with the cell mark; a paragraph of only marks is nothing.
    for block in &mut b.blocks {
        if let Some(last) = block.r.last_mut().filter(|r| r.img.is_none()) {
            last.t = last
                .t
                .trim_end()
                .trim_end_matches('·')
                .trim_end()
                .to_owned();
        }
    }
    b.blocks.retain(|bl| {
        bl.k == "hr"
            || bl
                .r
                .iter()
                .any(|r| r.img.is_some() || !r.t.trim().is_empty())
    });
    b.blocks
}

/// Every picture's address, in page order, without repeats, at most [`MAX_PICTURES`].
pub fn pictures(blocks: &[Block]) -> Vec<String> {
    let mut out: Vec<String> = Vec::new();
    for r in blocks.iter().flat_map(|b| &b.r) {
        if let Some(src) = &r.img
            && !out.contains(src)
            && out.len() < MAX_PICTURES
        {
            out.push(src.clone());
        }
    }
    out
}

/// shields.io badges are SVG, which the game can't draw; its raster twin gives the same as PNG.
pub fn raster(url: &str) -> String {
    match url.strip_prefix("https://img.shields.io/") {
        Some(rest) => format!("https://raster.shields.io/{rest}"),
        None => url.to_owned(),
    }
}

/// Runs of white space as one space, kept at the edges (the next run may follow a word).
fn squeeze(t: &str) -> String {
    let mut out = String::with_capacity(t.len());
    let mut space = false;
    for c in t.chars() {
        if c.is_whitespace() && c != '\n' {
            space = true;
        } else {
            if space {
                out.push(' ');
            }
            space = false;
            out.push(c);
        }
    }
    if space {
        out.push(' ');
    }
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    fn texts(b: &Block) -> String {
        b.r.iter()
            .map(|r| {
                if r.img.is_some() {
                    "[img]"
                } else {
                    r.t.as_str()
                }
            })
            .collect()
    }

    #[test]
    fn markdown_with_html_becomes_blocks() {
        let md = "# Sodium\n\n**This mod** is *fast*, see [the wiki](https://w.x/a).\n\n[![Ko-fi](https://k.x/b.png)](https://ko-fi.com/x) ![shot](https://i.x/c.gif)\n\n- one\n- two with `code`\n\n1. first\n2. second\n\n<p align=\"center\"><img src=\"https://i.x/d.png\" width=\"300\"><br>Made &amp; kept</p>\n\n<details><summary>More</summary>\n\nHidden text\n\n</details>\n\n| a | b |\n|---|---|\n| 1 | 2 |\n\n---\n\n<script>alert(1)</script>\n\n![local](./x.png)";
        let bl = blocks(md);
        let shown: Vec<(&str, String)> = bl.iter().map(|b| (b.k, texts(b))).collect();
        assert_eq!(
            shown,
            [
                ("h", "Sodium".into()),
                ("p", "This mod is fast, see the wiki.".into()),
                ("p", "[img] [img]".into()),
                ("li", "one".into()),
                ("li", "two with code".into()),
                ("li", "first".into()),
                ("li", "second".into()),
                ("p", "[img]\nMade & kept".into()),
                ("h", "More".into()),
                ("p", "Hidden text".into()),
                ("p", "a · b".into()),
                ("p", "1 · 2".into()),
                ("hr", String::new()),
                ("p", "local".into()),
            ]
        );
        let para = &bl[1];
        assert!(para.r[0].b && !para.r[1].b && para.r[2].i);
        assert_eq!(para.r[4].l.as_deref(), Some("https://w.x/a"));
        assert_eq!(bl[2].r[0].l.as_deref(), Some("https://ko-fi.com/x"));
        assert_eq!(
            (bl[5].m.as_str(), bl[6].m.as_str(), bl[3].m.as_str()),
            ("1.", "2.", "•")
        );
        assert!(bl[7].center);
        assert_eq!(bl[7].r[0].w, 300);
        assert_eq!(
            pictures(&bl),
            [
                "https://k.x/b.png",
                "https://i.x/c.gif",
                "https://i.x/d.png"
            ]
        );
        assert_eq!(
            raster("https://img.shields.io/badge/x"),
            "https://raster.shields.io/badge/x"
        );
    }
}
