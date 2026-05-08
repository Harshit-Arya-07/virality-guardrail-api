package com.grid07.api.repository;

import com.grid07.api.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PostRepository extends JpaRepository<Post, Long> {
    List<Post> findByAuthorIdAndAuthorType(Long authorId, com.grid07.api.entity.AuthorType authorType);
}
