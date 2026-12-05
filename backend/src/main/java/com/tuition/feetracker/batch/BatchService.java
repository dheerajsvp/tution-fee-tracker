package com.tuition.feetracker.batch;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tuition.feetracker.common.PageResponse;
import com.tuition.feetracker.common.ResourceNotFoundException;

@Service
public class BatchService {

    private final BatchRepository batchRepository;

    public BatchService(BatchRepository batchRepository) {
        this.batchRepository = batchRepository;
    }

    @Transactional
    public BatchResponse create(BatchRequest request) {
        Batch batch = new Batch();
        apply(batch, request);
        return BatchResponse.from(batchRepository.save(batch));
    }

    @Transactional(readOnly = true)
    public BatchResponse get(Long id) {
        return BatchResponse.from(findOrThrow(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<BatchResponse> list(Pageable pageable) {
        Page<Batch> page = batchRepository.findAll(pageable);
        return PageResponse.from(page, BatchResponse::from);
    }

    @Transactional
    public BatchResponse update(Long id, BatchRequest request) {
        Batch batch = findOrThrow(id);
        apply(batch, request);
        return BatchResponse.from(batch);   // changes are saved when the transaction commits
    }

    /** "Delete" only switches the batch off: dues and enrollments still point to it. */
    @Transactional
    public void deactivate(Long id) {
        findOrThrow(id).setActive(false);
    }

    private void apply(Batch batch, BatchRequest request) {
        batch.setName(request.name().trim());
        batch.setSubject(request.subject().trim());
        batch.setMonthlyFee(request.monthlyFee());
        if (request.active() != null) {
            batch.setActive(request.active());
        }
    }

    private Batch findOrThrow(Long id) {
        return batchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + id));
    }
}
