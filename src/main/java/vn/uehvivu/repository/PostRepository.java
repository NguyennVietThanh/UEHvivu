package vn.uehvivu.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.uehvivu.domain.Post;

public interface PostRepository extends JpaRepository<Post, Long> {
  List<Post> findByPublishedTrueOrderByPublishedAtDesc();

  org.springframework.data.domain.Page<Post> findByPublishedTrue(
      org.springframework.data.domain.Pageable pageable);

  List<Post> findAllByOrderByUpdatedAtDesc();

  Optional<Post> findBySlugAndPublishedTrue(String slug);

  Optional<Post> findBySlug(String slug);
}
