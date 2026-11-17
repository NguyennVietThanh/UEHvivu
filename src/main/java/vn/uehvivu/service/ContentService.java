package vn.uehvivu.service;

import java.text.Normalizer;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.uehvivu.domain.*;
import vn.uehvivu.repository.*;
import vn.uehvivu.web.Dtos.*;

/** Travel-guide posts and FAQ that admins edit; replaces text hard-coded in templates. */
@Service
public class ContentService {
  private final PostRepository posts;
  private final FaqRepository faqs;

  public ContentService(PostRepository p, FaqRepository f) {
    posts = p;
    faqs = f;
  }

  /** A rendered piece of a post body: "h2" and "p" use text, "ul" uses items. */
  public record Block(String type, String text, List<String> items) {}

  /**
   * Splits a plain-text body: "## " starts a heading, "- " a list item, a blank line ends a
   * paragraph. Nothing is interpreted as HTML; templates print every piece as text.
   */
  public static List<Block> blocks(String body) {
    var result = new ArrayList<Block>();
    var paragraph = new StringBuilder();
    var items = new ArrayList<String>();
    for (String raw : body.split("\\R")) {
      String line = raw.strip();
      boolean item = line.startsWith("- ");
      boolean heading = line.startsWith("## ");
      if (!item && !items.isEmpty()) {
        result.add(new Block("ul", "", List.copyOf(items)));
        items.clear();
      }
      if ((item || heading || line.isEmpty()) && !paragraph.isEmpty()) {
        result.add(new Block("p", paragraph.toString(), List.of()));
        paragraph.setLength(0);
      }
      if (item) items.add(line.substring(2).strip());
      else if (heading) result.add(new Block("h2", line.substring(3).strip(), List.of()));
      else if (!line.isEmpty()) paragraph.append(paragraph.isEmpty() ? "" : " ").append(line);
    }
    if (!items.isEmpty()) result.add(new Block("ul", "", List.copyOf(items)));
    if (!paragraph.isEmpty()) result.add(new Block("p", paragraph.toString(), List.of()));
    return result;
  }

  /** "Đi Đà Lạt mùa đông" becomes "di-da-lat-mua-dong". */
  static String slugify(String text) {
    String plain =
        Normalizer.normalize(text.toLowerCase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "");
    String slug = plain.replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
    return slug.length() > 80 ? slug.substring(0, 80).replaceAll("-+$", "") : slug;
  }

  public List<Post> publishedPosts() {
    return posts.findByPublishedTrueOrderByPublishedAtDesc();
  }

  public Page<Post> publishedPostPage(int page, int size) {
    return Pages.clamped(
        page,
        p ->
            posts.findByPublishedTrue(
                PageRequest.of(p, size, Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id")))));
  }

  /** All posts, drafts included, most recently edited first. */
  public Page<Post> postPage(int page, int size) {
    return Pages.clamped(
        page,
        p ->
            posts.findAll(
                PageRequest.of(p, size, Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")))));
  }

  public Page<Faq> faqPage(int page, int size) {
    return Pages.clamped(
        page, p -> faqs.findAll(PageRequest.of(p, size, Sort.by("sortOrder", "id"))));
  }

  public Post publishedPost(String slug) {
    return posts
        .findBySlugAndPublishedTrue(slug)
        .orElseThrow(() -> new Problem(404, "Không tìm thấy bài viết"));
  }

  public List<Faq> publishedFaqs() {
    return faqs.findByPublishedTrueOrderBySortOrderAscIdAsc();
  }

  public List<Post> allPosts() {
    return posts.findAllByOrderByUpdatedAtDesc();
  }

  public List<Faq> allFaqs() {
    return faqs.findAllByOrderBySortOrderAscIdAsc();
  }

  @Transactional
  public Post savePost(Long id, PostInput input) {
    Post post =
        id == null
            ? new Post()
            : posts.findById(id).orElseThrow(() -> new Problem(404, "Không tìm thấy bài viết"));
    String slug =
        input.slug() == null || input.slug().isBlank()
            ? slugify(input.title())
            : input.slug().trim().toLowerCase(Locale.ROOT);
    if (slug.length() > 80 || !slug.matches("[a-z0-9]+(-[a-z0-9]+)*"))
      throw new Problem(
          400, "Đường dẫn chỉ gồm chữ thường không dấu, số và dấu gạch ngang (tối đa 80 ký tự).");
    var same = posts.findBySlug(slug);
    if (same.isPresent() && !same.get().id.equals(post.id))
      throw new Problem(409, "Đường dẫn này đã dùng cho bài viết khác.");
    var now = LocalDateTime.now(ZoneOffset.UTC);
    post.slug = slug;
    post.title = input.title().trim();
    post.summary = input.summary().trim();
    post.body = input.body().strip();
    post.imageKey = input.imageKey();
    if (input.published() && post.publishedAt == null) post.publishedAt = now;
    post.published = input.published();
    post.updatedAt = now;
    return posts.save(post);
  }

  @Transactional
  public Post deletePost(Long id) {
    var post = posts.findById(id).orElseThrow(() -> new Problem(404, "Không tìm thấy bài viết"));
    posts.delete(post);
    return post;
  }

  @Transactional
  public Faq saveFaq(Long id, FaqInput input) {
    Faq faq =
        id == null
            ? new Faq()
            : faqs.findById(id).orElseThrow(() -> new Problem(404, "Không tìm thấy câu hỏi"));
    faq.question = input.question().trim();
    faq.answer = input.answer().trim();
    faq.sortOrder = input.sortOrder();
    faq.published = input.published();
    return faqs.save(faq);
  }

  @Transactional
  public Faq deleteFaq(Long id) {
    var faq = faqs.findById(id).orElseThrow(() -> new Problem(404, "Không tìm thấy câu hỏi"));
    faqs.delete(faq);
    return faq;
  }
}
