package org.example.sclab4.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.example.sclab4.dto.AccountDto;
import org.example.sclab4.dto.CategoryDto;
import org.example.sclab4.dto.CreateAccountRequest;
import org.example.sclab4.dto.CreateCategoryRequest;
import org.example.sclab4.dto.CreateRecordRequest;
import org.example.sclab4.dto.RecordDto;
import org.example.sclab4.dto.UserDto;
import org.example.sclab4.entity.AccountEntity;
import org.example.sclab4.entity.CategoryEntity;
import org.example.sclab4.entity.RecordEntity;
import org.example.sclab4.entity.UserEntity;
import org.example.sclab4.exception.BusinessException;
import org.example.sclab4.exception.ForbiddenException;
import org.example.sclab4.exception.ResourceNotFoundException;
import org.example.sclab4.repository.AccountRepository;
import org.example.sclab4.repository.CategoryRepository;
import org.example.sclab4.repository.RecordRepository;
import org.example.sclab4.repository.UserRepository;
import org.example.sclab4.security.AuthenticatedUser;
import org.example.sclab4.validation.DtoValidator;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpenseService {

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final AccountRepository accountRepository;
    private final RecordRepository recordRepository;
    private final DtoValidator dtoValidator;
    private final Clock clock;

    public ExpenseService(
            UserRepository userRepository,
            CategoryRepository categoryRepository,
            AccountRepository accountRepository,
            RecordRepository recordRepository,
            DtoValidator dtoValidator,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.accountRepository = accountRepository;
        this.recordRepository = recordRepository;
        this.dtoValidator = dtoValidator;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<UserDto> getAllUsers(AuthenticatedUser actor) {
        if (!actor.isAdmin() && !actor.isAuditor()) {
            throw new ForbiddenException("Insufficient privileges");
        }
        return userRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .map(this::toUserDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(Long userId, AuthenticatedUser actor) {
        if (!actor.isAdmin() && !actor.isAuditor() && !actor.userId().equals(userId)) {
            throw new ResourceNotFoundException("User with id " + userId + " not found");
        }
        return toUserDto(findUserOrThrow(userId));
    }

    @Transactional
    public UserDto updateUserRole(Long userId, String role, AuthenticatedUser actor) {
        if (!actor.isAdmin()) {
            throw new ForbiddenException("Insufficient privileges");
        }
        UserEntity user = findUserOrThrow(userId);
        user.setRole(role);
        return toUserDto(userRepository.save(user));
    }

    @Transactional
    public void deleteUser(Long userId, AuthenticatedUser actor) {
        if (!actor.isAdmin()) {
            throw new ForbiddenException("Insufficient privileges");
        }
        userRepository.delete(findUserOrThrow(userId));
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> getCategories(AuthenticatedUser actor) {
        List<CategoryEntity> categories = (actor.isAdmin() || actor.isAuditor())
                ? categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                : categoryRepository.findVisibleForUser(actor.userId());
        return categories.stream().map(this::toCategoryDto).toList();
    }

    @Transactional
    public CategoryDto createGlobalCategory(CreateCategoryRequest request, AuthenticatedUser actor) {
        if (!actor.isAdmin()) {
            throw new ForbiddenException("Insufficient privileges");
        }
        dtoValidator.validate(request);
        CategoryEntity saved = categoryRepository.save(
                new CategoryEntity(request.name().trim(), true, null));
        return toCategoryDto(saved);
    }

    @Transactional
    public CategoryDto createPersonalCategory(CreateCategoryRequest request, AuthenticatedUser actor) {
        if (actor.isAuditor()) {
            throw new ForbiddenException("Auditors have read-only access");
        }
        dtoValidator.validate(request);
        UserEntity owner = findUserOrThrow(actor.userId());
        CategoryEntity saved = categoryRepository.save(
                new CategoryEntity(request.name().trim(), false, owner));
        return toCategoryDto(saved);
    }

    @Transactional
    public void deleteCategory(Long categoryId, AuthenticatedUser actor) {
        if (actor.isAuditor()) {
            throw new ForbiddenException("Auditors have read-only access");
        }
        CategoryEntity category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category with id " + categoryId + " not found"));
        if (category.isGlobal()) {
            if (!actor.isAdmin()) {
                throw new ForbiddenException("Only admin can delete global categories");
            }
        } else if (!actor.isAdmin()
                && (category.getOwner() == null || !category.getOwner().getId().equals(actor.userId()))) {
            throw new ResourceNotFoundException("Category with id " + categoryId + " not found");
        }
        categoryRepository.delete(category);
    }

    @Transactional
    public AccountDto createAccount(CreateAccountRequest request, AuthenticatedUser actor) {
        if (actor.isAuditor()) {
            throw new ForbiddenException("Auditors have read-only access");
        }
        dtoValidator.validate(request);
        Long targetUserId = request.userId() == null ? actor.userId() : request.userId();
        if (!actor.isAdmin() && !targetUserId.equals(actor.userId())) {
            throw new ForbiddenException("Cannot create account for another user");
        }
        UserEntity user = findUserOrThrow(targetUserId);
        BigDecimal balance = request.balance() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : request.balance().setScale(2, RoundingMode.HALF_UP);
        return toAccountDto(accountRepository.save(new AccountEntity(user, balance)));
    }

    @Transactional(readOnly = true)
    public AccountDto getAccountById(Long accountId, AuthenticatedUser actor) {
        AccountEntity account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account with id " + accountId + " not found"));
        if (!actor.isAdmin() && !actor.isAuditor()
                && !account.getUser().getId().equals(actor.userId())) {
            throw new ResourceNotFoundException("Account with id " + accountId + " not found");
        }
        return toAccountDto(account);
    }

    @Transactional(readOnly = true)
    public List<AccountDto> getAccounts(Long userId, AuthenticatedUser actor) {
        Long targetUserId = userId;
        if (!actor.isAdmin() && !actor.isAuditor()) {
            if (targetUserId != null && !targetUserId.equals(actor.userId())) {
                throw new ForbiddenException("Cannot view accounts of another user");
            }
            targetUserId = actor.userId();
        }
        List<AccountEntity> accounts = targetUserId == null
                ? accountRepository.findAll(Sort.by(Sort.Direction.ASC, "id"))
                : accountRepository.findByUserIdOrderByIdAsc(targetUserId);
        return accounts.stream().map(this::toAccountDto).toList();
    }

    @Transactional
    public AccountDto topUpAccount(Long accountId, BigDecimal amount, AuthenticatedUser actor) {
        if (actor.isAuditor()) {
            throw new ForbiddenException("Auditors have read-only access");
        }
        AccountEntity account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account with id " + accountId + " not found"));
        if (!actor.isAdmin() && !account.getUser().getId().equals(actor.userId())) {
            throw new ResourceNotFoundException("Account with id " + accountId + " not found");
        }
        account.setBalance(account.getBalance().add(amount.setScale(2, RoundingMode.HALF_UP)));
        return toAccountDto(accountRepository.save(account));
    }

    @Transactional
    public RecordDto createRecord(CreateRecordRequest request, AuthenticatedUser actor) {
        if (actor.isAuditor()) {
            throw new ForbiddenException("Auditors have read-only access");
        }
        dtoValidator.validate(request);
        Long targetUserId = request.userId() == null ? actor.userId() : request.userId();
        if (!actor.isAdmin() && !targetUserId.equals(actor.userId())) {
            throw new ForbiddenException("Cannot create record for another user");
        }

        UserEntity user = findUserOrThrow(targetUserId);
        CategoryEntity category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category with id " + request.categoryId() + " not found"));
        if (!category.isGlobal()
                && (category.getOwner() == null || !category.getOwner().getId().equals(targetUserId))
                && !actor.isAdmin()) {
            throw new ResourceNotFoundException("Category with id " + request.categoryId() + " not found");
        }

        AccountEntity account = resolveAccountForExpense(targetUserId, request.accountId());
        BigDecimal amount = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (account.getBalance().compareTo(amount) < 0) {
            throw new BusinessException("insufficient_funds", "Insufficient account balance");
        }

        account.setBalance(account.getBalance().subtract(amount));
        accountRepository.save(account);

        RecordEntity saved = recordRepository.save(new RecordEntity(
                user,
                category,
                account,
                amount,
                Instant.now(clock).truncatedTo(ChronoUnit.SECONDS)
        ));
        return new RecordDto(
                saved.getId(),
                user.getId(),
                category.getId(),
                account.getId(),
                saved.getCreatedAt(),
                saved.getAmount(),
                account.getBalance()
        );
    }

    @Transactional(readOnly = true)
    public RecordDto getRecordById(Long recordId, AuthenticatedUser actor) {
        RecordEntity record = recordRepository.findById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Record with id " + recordId + " not found"));
        if (!actor.isAdmin() && !actor.isAuditor()
                && !record.getUser().getId().equals(actor.userId())) {
            throw new ResourceNotFoundException("Record with id " + recordId + " not found");
        }
        return toRecordDto(record);
    }

    @Transactional
    public void deleteRecord(Long recordId, AuthenticatedUser actor) {
        if (actor.isAuditor()) {
            throw new ForbiddenException("Auditors have read-only access");
        }
        RecordEntity record = recordRepository.findById(recordId)
                .orElseThrow(() -> new ResourceNotFoundException("Record with id " + recordId + " not found"));
        if (!actor.isAdmin() && !record.getUser().getId().equals(actor.userId())) {
            throw new ResourceNotFoundException("Record with id " + recordId + " not found");
        }
        recordRepository.delete(record);
    }

    @Transactional(readOnly = true)
    public List<RecordDto> filterRecords(Long userId, Long categoryId, AuthenticatedUser actor) {
        if (userId == null && categoryId == null) {
            throw new BusinessException(
                    "invalid_request",
                    "At least one query parameter ('user_id' or 'category_id') is required for filtration"
            );
        }
        Long effectiveUserId = userId;
        if (!actor.isAdmin() && !actor.isAuditor()) {
            if (userId != null && !userId.equals(actor.userId())) {
                throw new ForbiddenException("Cannot filter records of another user");
            }
            effectiveUserId = actor.userId();
        }
        return recordRepository.filterRecords(effectiveUserId, categoryId).stream()
                .map(this::toRecordDto)
                .toList();
    }

    private AccountEntity resolveAccountForExpense(Long userId, Long requestedAccountId) {
        if (requestedAccountId != null) {
            AccountEntity account = accountRepository.findByIdForUpdate(requestedAccountId)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Account with id " + requestedAccountId + " not found"));
            if (!account.getUser().getId().equals(userId)) {
                throw new BusinessException("invalid_request", "Account does not belong to the user");
            }
            return account;
        }
        List<AccountEntity> accounts = accountRepository.findByUserIdForUpdate(userId);
        if (accounts.isEmpty()) {
            throw new BusinessException("insufficient_funds", "Insufficient account balance");
        }
        return accounts.get(0);
    }

    private UserEntity findUserOrThrow(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + userId + " not found"));
    }

    private UserDto toUserDto(UserEntity entity) {
        return new UserDto(entity.getId(), entity.getUsername(), entity.getName(), entity.getRole());
    }

    private CategoryDto toCategoryDto(CategoryEntity entity) {
        return new CategoryDto(
                entity.getId(),
                entity.getName(),
                entity.isGlobal(),
                entity.getOwner() == null ? null : entity.getOwner().getId()
        );
    }

    private AccountDto toAccountDto(AccountEntity entity) {
        return new AccountDto(entity.getId(), entity.getUser().getId(), entity.getBalance());
    }

    private RecordDto toRecordDto(RecordEntity entity) {
        return new RecordDto(
                entity.getId(),
                entity.getUser().getId(),
                entity.getCategory().getId(),
                entity.getAccount().getId(),
                entity.getCreatedAt(),
                entity.getAmount(),
                null
        );
    }
}
