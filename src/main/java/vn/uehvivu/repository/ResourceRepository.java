package vn.uehvivu.repository;

import java.time.*;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import vn.uehvivu.domain.Resource;

public interface ResourceRepository extends JpaRepository<Resource, Long> {}
