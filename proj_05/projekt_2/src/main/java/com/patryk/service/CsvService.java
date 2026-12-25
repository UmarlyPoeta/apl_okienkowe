package com.patryk.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.patryk.exception.NotFoundException;
import com.patryk.io.BranchCsvRow;
import com.patryk.io.CsvMapper;
import com.patryk.repository.BranchRepository;

/** Generuje cennik w formacie CSV. */
@Service
@Transactional(readOnly = true)
public class CsvService {

    private final CsvMapper<BranchCsvRow> mapper = new CsvMapper<>(BranchCsvRow.class);
    private final BranchRepository branches;

    public CsvService(BranchRepository branches) {
        this.branches = branches;
    }

    public String exportAll() {
        return mapper.write(branches.findCsvRows());
    }

    public String exportBranch(Long id) {
        List<BranchCsvRow> rows = branches.findCsvRows(id);
        if (rows.isEmpty()) {
            throw NotFoundException.branch(id);
        }
        return mapper.write(rows);
    }
}
