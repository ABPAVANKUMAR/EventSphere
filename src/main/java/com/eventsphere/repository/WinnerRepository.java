package com.eventsphere.repository;
import com.eventsphere.entity.Winner;
import com.eventsphere.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface WinnerRepository extends JpaRepository<Winner,Long> {
    List<Winner> findByStudent(User student);
}
