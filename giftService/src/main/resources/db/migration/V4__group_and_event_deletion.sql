-- Keep dependent records consistent when a group, event or recipient is deleted.
ALTER TABLE group_member DROP CONSTRAINT group_member_group_id_fkey,
    ADD CONSTRAINT group_member_group_id_fkey FOREIGN KEY (group_id) REFERENCES gift_group(id) ON DELETE CASCADE;
ALTER TABLE group_invite DROP CONSTRAINT group_invite_group_id_fkey,
    ADD CONSTRAINT group_invite_group_id_fkey FOREIGN KEY (group_id) REFERENCES gift_group(id) ON DELETE CASCADE;
ALTER TABLE gift_event DROP CONSTRAINT gift_event_group_id_fkey,
    ADD CONSTRAINT gift_event_group_id_fkey FOREIGN KEY (group_id) REFERENCES gift_group(id) ON DELETE CASCADE;
ALTER TABLE event_recipient DROP CONSTRAINT event_recipient_event_id_fkey,
    ADD CONSTRAINT event_recipient_event_id_fkey FOREIGN KEY (event_id) REFERENCES gift_event(id) ON DELETE CASCADE;
ALTER TABLE gift_wish DROP CONSTRAINT gift_wish_event_id_fkey,
    ADD CONSTRAINT gift_wish_event_id_fkey FOREIGN KEY (event_id) REFERENCES gift_event(id) ON DELETE CASCADE;
ALTER TABLE gift_wish DROP CONSTRAINT gift_wish_event_id_recipient_id_fkey,
    ADD CONSTRAINT gift_wish_event_id_recipient_id_fkey FOREIGN KEY (event_id, recipient_id)
        REFERENCES event_recipient(event_id, user_id) ON DELETE CASCADE;
