# Changelog

### another.im 1.2.1
* Updated store screenshots
* Minor metadata fixes

### another.im 1.2.0
* Material 3 UI with Dynamic Colors support
* OLED (true black) theme
* Local database encryption
* Scheduled messages
* Local message deletion
* OMEMO enabled by default
* Calendar view for messages
* Fullscreen avatar viewer
* Swipe-to-reply in both directions
* Customizable "require password after timeout"
* Large font option
* Message Displayed Synchronization (XEP-0490)
* Always show presence status in direct chats
* More reliable reply rendering and fallback parsing
* Database reliability improvements
* Numerous crash and UI fixes (MUC PMs, image attaching, backups, archived messages, theme switching)

### another.im 1.0.1
* Fixed message input focus loss
* Addressed potential crashes caused by NullPointerException (NPE)

### another.im 1.0.0
* Implementation of OTR chats
* Rebranding from Conversation Clasic to another.im
* UI improvements and bug fixes

### Conversations Classic 2.3.1
* Added account indicator
* Group chats are now marked with an additional icon
* Saved messages now have a brighter background color
* Added nickname in reply in Multi-User Chats(MUC)
* Contact status is now displayed separately
* Updated Russian and Ukrainian localizations

### Conversations Classic 2.3.0
* Add Cheogram mention on about screen
* Fix save to downloads menu item visibility
* Update Russian and Ukrainian localizations
* Update caps node field
* Notifications throttling setting for all conversations
* Fix gestures handling conflict in commands
* Support navigation via nav bar
* Per conversation custom backgrounds
* Use original file name in chat attachements
* Support avatars shape customization
* Medium font for unread conversation title
* New settings screen
* Show MUC subject as a pinned message

### Conversations Classic 2.2.4
* Get rid of outdated kernel version calculation code
* Fix contact long click crash
* Clean code and optimize imports
* Render reply message author name on the top of replied text
* Fix conversation position handling while grouping enabled
* Properly show contact name in MUC

### Conversations Classic 2.2.2

_The app was forked from Conversations Version 2.13.0 and renamed to Conversations Classic._

* Numerous small fixes
* Info about PM on MUC details screen
* Temporary disable domain JID sanity check
* Support 'Save to downloads' action for attachments
* Reactions
* New UI category in expert settings
* Better self contact handling
* Split roster by different accounts
* Group conversation by tags
* Save expanded items in persistent storage
* Fix not working accent color
* Support conversations grouping on ShareWith screen
* LED color changed to blue
* Show real reply text instead of fallback
* New launcher icons
* Fix multiline reply quote
* Fix swipe to reply handling
* Add leakCanary
* Log reason for SM resume failure
* Fix notifications fallback color
* Get rid of command blicks
* Add checkbox for auto downloading all files when connected to Wi-Fi
* Improve scroll to bottom button behavior
* Add notification sound throttling setting, per each contact separately
* Get rid of upstream bug reports system
* Add contact JID copy button
* Move restore backup button from context menu on welcome screen
* Improve replies on file or image messages
* Fix reactions handling in case of missing reply stanza
* Fix replies to audio messages
