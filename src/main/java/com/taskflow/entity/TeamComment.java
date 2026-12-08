package com.taskflow.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "team_comments")
public class TeamComment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_task_id", nullable = false, foreignKey = @ForeignKey(name = "fk_team_comments_task"))
    private TeamTask teamTask;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, foreignKey = @ForeignKey(name = "fk_team_comments_author"))
    private User author;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TeamTask getTeamTask() {
        return teamTask;
    }

    public void setTeamTask(TeamTask teamTask) {
        this.teamTask = teamTask;
    }

    public User getAuthor() {
        return author;
    }

    public void setAuthor(User author) {
        this.author = author;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
