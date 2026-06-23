package eu.siacs.conversations.persistance;

import android.database.Cursor;

import net.zetetic.database.sqlcipher.SQLiteDatabase;

import org.whispersystems.libsignal.IdentityKey;
import org.whispersystems.libsignal.IdentityKeyPair;
import org.whispersystems.libsignal.SignalProtocolAddress;
import org.whispersystems.libsignal.state.PreKeyRecord;
import org.whispersystems.libsignal.state.SessionRecord;
import org.whispersystems.libsignal.state.SignedPreKeyRecord;

import java.io.File;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import eu.siacs.conversations.crypto.axolotl.FingerprintStatus;
import eu.siacs.conversations.entities.Account;
import eu.siacs.conversations.entities.Conversation;
import eu.siacs.conversations.entities.Message;
import eu.siacs.conversations.entities.PresenceTemplate;
import eu.siacs.conversations.entities.Roster;
import eu.siacs.conversations.entities.ServiceDiscoveryResult;
import eu.siacs.conversations.services.ShortcutService;
import eu.siacs.conversations.utils.Resolver;
import eu.siacs.conversations.xmpp.Jid;
import eu.siacs.conversations.xmpp.mam.MamReference;

public interface DatabaseBackend {
    SQLiteDatabase getWritableDatabase();
    SQLiteDatabase getReadableDatabase();

    boolean requiresMessageIndexRebuild();
    void rebuildMessagesIndex();
    void createConversation(Conversation conversation);
    void createMessage(Message message);
    void createAccount(Account account);
    void insertDiscoveryResult(ServiceDiscoveryResult result);
    ServiceDiscoveryResult findDiscoveryResult(final String hash, final String ver);
    void saveResolverResult(String domain, Resolver.Result result);
    Resolver.Result findResolverResult(String domain);
    void insertPresenceTemplate(PresenceTemplate template);
    List<PresenceTemplate> getPresenceTemplates();
    CopyOnWriteArrayList<Conversation> getConversations(int status);
    ArrayList<Message> getMessages(Conversation conversations, int limit);
    ArrayList<Message> getMessagesNearUuid(Conversation conversation, int limit, String uuid);
    ArrayList<Message> getMessagesByIds(Conversation conversation, Set<String> ids);
    ArrayList<Message> getMessages(Conversation conversation, int limit, long timestamp, boolean isForward);
    Cursor getMessageSearchCursor(final List<String> term, final String uuid);
    List<String> markFileAsDeleted(final File file, final boolean internal);
    void markFileAsDeleted(List<String> uuids);
    void markFilesAsChanged(List<FilePathInfo> files);
    List<FilePathInfo> getFilePathInfo();
    List<FilePath> getRelativeFilePaths(String account, Jid jid, int limit);
    Map<Integer, FilePath> getRelativeFilePathsForConversationForMonth(String uuid, int year, int month);
    Message getMessageWithServerMsgId(
            final Conversation conversation, final String messageId);
    Message getMessageWithUuidOrRemoteId(
            final Conversation conversation, final String messageId);
    Conversation findConversation(final String uuid);
    Conversation findConversation(final Account account, final Jid contactJid, final Jid counterpart);
    String findConversationUuid(final Jid account, final Jid jid);
    boolean deleteConversation(final Account account, final Jid contactJid, final Jid counterpart);
    void updateConversation(final Conversation conversation);
    List<Account> getAccounts();
    List<Jid> getAccountJids(final boolean enabledOnly);
    boolean updateAccount(Account account);
    boolean deleteAccount(final Account account);
    boolean updateMessage(final Message message, final boolean includeBody);
    boolean updateMessage(final Message message, final String uuid);
    void readRoster(Roster roster);
    void writeRoster(final Roster roster);
    void deleteMessageInConversation(Conversation conversation, Message message);
    void deleteMessagesInConversation(Conversation conversation);
    void expireOldMessages(long timestamp);
    MamReference getLastMessageReceived(Account account);
    long getLastTimeFingerprintUsed(Account account, String fingerprint);
    MamReference getLastClearDate(Account account);
    SessionRecord loadSession(Account account, SignalProtocolAddress contact);
    List<Integer> getSubDeviceSessions(Account account, SignalProtocolAddress contact);
    List<String> getKnownSignalAddresses(Account account);
    boolean containsSession(Account account, SignalProtocolAddress contact);
    void storeSession(
            Account account, SignalProtocolAddress contact, SessionRecord session);
    void deleteSession(Account account, SignalProtocolAddress contact);
    void deleteAllSessions(Account account, SignalProtocolAddress contact);
    PreKeyRecord loadPreKey(Account account, int preKeyId);
    boolean containsPreKey(Account account, int preKeyId);
    void storePreKey(Account account, PreKeyRecord record);
    int deletePreKey(Account account, int preKeyId);
    SignedPreKeyRecord loadSignedPreKey(Account account, int signedPreKeyId);
    List<SignedPreKeyRecord> loadSignedPreKeys(Account account);
    int getSignedPreKeysCount(Account account);
    boolean containsSignedPreKey(Account account, int signedPreKeyId);
    void storeSignedPreKey(Account account, SignedPreKeyRecord record);
    void deleteSignedPreKey(Account account, int signedPreKeyId);
    IdentityKeyPair loadOwnIdentityKeyPair(Account account);
    Set<IdentityKey> loadIdentityKeys(Account account, String name);
    Set<IdentityKey> loadIdentityKeys(
            Account account, String name, FingerprintStatus status);
    long numTrustedKeys(Account account, String name);
    void storePreVerification(
            Account account, String name, String fingerprint, FingerprintStatus status);
    FingerprintStatus getFingerprintStatus(Account account, String fingerprint);
    boolean setIdentityKeyTrust(
            Account account, String fingerprint, FingerprintStatus fingerprintStatus);
    boolean setIdentityKeyCertificate(
            Account account, String fingerprint, X509Certificate x509Certificate);
    X509Certificate getIdentityKeyCertifcate(Account account, String fingerprint);
    void storeIdentityKey(
            Account account, String name, IdentityKey identityKey, FingerprintStatus status);
    void storeOwnIdentityKeyPair(Account account, IdentityKeyPair identityKeyPair);
    void wipeAxolotlDb(Account account);
    List<ShortcutService.FrequentContact> getFrequentContacts(final int days);
    Map<Integer, Integer> getMessagesCountGroupByDay(String conversationUuid, int year, int month);
}
