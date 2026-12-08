package com.taskflow.service;

import com.taskflow.dto.note.NoteRequest;
import com.taskflow.dto.note.NoteResponse;
import java.util.List;

public interface NoteService {

    List<NoteResponse> getNotes(Long userId, String query);

    NoteResponse create(Long userId, NoteRequest request);

    NoteResponse update(Long userId, Long noteId, NoteRequest request);

    NoteResponse togglePin(Long userId, Long noteId);

    void delete(Long userId, Long noteId);
}
