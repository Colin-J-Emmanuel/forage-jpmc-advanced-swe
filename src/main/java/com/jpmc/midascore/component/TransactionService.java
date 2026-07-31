package com.jpmc.midascore.component;

import com.jpmc.midascore.entity.TransactionRecord;
import com.jpmc.midascore.entity.UserRecord;
import com.jpmc.midascore.foundation.Incentive;
import com.jpmc.midascore.foundation.Transaction;
import com.jpmc.midascore.repository.TransactionRepository;
import com.jpmc.midascore.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TransactionService {

    private static final Logger logger = LoggerFactory.getLogger(TransactionService.class);
    private final UserRepository userRepository;
    private final TransactionRepository transactionRepository;
    private final IncentiveConduit incentiveConduit;

    public TransactionService(UserRepository userRepository, TransactionRepository transactionRepository,
    IncentiveConduit incentiveConduit) {
        this.userRepository = userRepository;
        this.transactionRepository = transactionRepository;
        this.incentiveConduit = incentiveConduit;
    }

    public void process(Transaction transaction) {
        UserRecord sender = userRepository.findById(transaction.getSenderId());
        UserRecord recipient = userRepository.findById(transaction.getRecipientId());

        // Validation: both users must exist, and sender must have enough balance
        if (sender == null || recipient == null) {
            logger.info("Discarded transaction (insufficient funds): {}", transaction);
            return;
        }
        if (sender.getBalance() < transaction.getAmount()) {
            logger.info("Discarded transaction (insufficient funds): {}", transaction);
            return;
        }

        // Call the external incentive API
        Incentive incentive = incentiveConduit.getIncentive(transaction);
        float incentiveAmount = incentive.getAmount();

        // Apply the transfer: sender loses only the amount; recipient gains amount + incentive
        sender.setBalance(sender.getBalance() - transaction.getAmount());
        recipient.setBalance(recipient.getBalance() + transaction.getAmount() + incentiveAmount);
        userRepository.save(sender);
        userRepository.save(recipient);

        // Record the transaction
        TransactionRecord record = new TransactionRecord(sender, recipient, transaction.getAmount(), incentiveAmount);
        transactionRepository.save(record);
        logger.info("Processed transaction: {}", transaction, incentiveAmount);
    }
}
