package vn.uehvivu.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** A travel-guide article. The body is plain text: "## " starts a heading, "- " a list item. */
@Entity
@Table(name = "posts")
public class Post {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long id;

  @Column(nullable = false, unique = true, length = 80)
  public String slug;

  @Column(nullable = false, length = 160)
  public String title;

  @Column(nullable = false, length = 300)
  public String summary;

  @Column(nullable = false, length = 4000)
  public String body;

  @Column(nullable = false, length = 20)
  public String imageKey;

  @Column(nullable = false)
  public boolean published;

  /** UTC; set the first time the post is published and kept on later edits. */
  public LocalDateTime publishedAt;

  @Column(nullable = false)
  public LocalDateTime updatedAt;
}
