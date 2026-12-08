package com.taskflow.service.impl;

import com.taskflow.dto.note.NoteRequest;
import com.taskflow.dto.note.NoteResponse;
import com.taskflow.entity.Note;
import com.taskflow.entity.Task;
import com.taskflow.entity.User;
import com.taskflow.exception.ResourceNotFoundException;
import com.taskflow.mapper.TaskFlowMapper;
import com.taskflow.repository.NoteRepository;
import com.taskflow.repository.TaskRepository;
import com.taskflow.repository.UserRepository;
import com.taskflow.service.NoteService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoteServiceImpl implements NoteService {

    private final NoteRepository noteRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;

    public NoteServiceImpl(
        NoteRepository noteRepository,
        UserRepository userRepository,
        TaskRepository taskRepository
    ) {
        this.noteRepository = noteRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoteResponse> getNotes(Long userId, String query) {
        List<Note> notes = (query == null || query.isBlank())
            ? noteRepository.findByUserIdOrdered(userId)
            : noteRepository.searchByUserId(userId, query.trim());
        return notes.stream().map(TaskFlowMapper::toNoteResponse).toList();
    }

    @Override
    @Transactional
    public NoteResponse create(Long userId, NoteRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        Note note = new Note();
        note.setUser(user);
        applyFields(userId, note, request);
        return TaskFlowMapper.toNoteResponse(noteRepository.save(note));
    }

    @Override
    @Transactional
    public NoteResponse update(Long userId, Long noteId, NoteRequest request) {
        Note note = noteRepository.findByIdAndUserId(noteId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Note not found."));
        applyFields(userId, note, request);
        return TaskFlowMapper.toNoteResponse(noteRepository.save(note));
    }

    @Override
    @Transactional
    public NoteResponse togglePin(Long userId, Long noteId) {
        Note note = noteRepository.findByIdAndUserId(noteId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Note not found."));
        note.setPinned(!note.isPinned());
        return TaskFlowMapper.toNoteResponse(noteRepository.save(note));
    }

    @Override
    @Transactional
    public void delete(Long userId, Long noteId) {
        Note note = noteRepository.findByIdAndUserId(noteId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Note not found."));
        noteRepository.delete(note);
    }

    private void applyFields(Long userId, Note note, NoteRequest request) {
        note.setTitle(request.title().trim());
        note.setContent(request.content() != null ? request.content().trim() : "");
        if (request.pinned() != null) {
            note.setPinned(request.pinned());
        }
        note.setColor(request.color() != null && !request.color().isBlank() ? request.color().trim() : "#ffffff");
        if (request.taskId() != null) {
            Task task = taskRepository.findByIdAndUserId(request.taskId(), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Associated task not found."));
            note.setTask(task);
        } else {
            note.setTask(null);
        }
    }
}
