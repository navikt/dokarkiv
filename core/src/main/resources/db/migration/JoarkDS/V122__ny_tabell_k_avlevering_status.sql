create table K_AVLEVERING_STATUS
(
    K_AVLEVERING_STATUS varchar2(128 char) not null primary key,
    DEKODE              varchar2(512 char) not null,
    DATO_OPPRETTET      timestamp          not null,
    OPPRETTET_AV        varchar2(128 char) not null,
    DATO_ENDRET         timestamp,
    ENDRET_AV           varchar2(128 char)
);

insert into K_AVLEVERING_STATUS (K_AVLEVERING_STATUS, DEKODE, DATO_OPPRETTET, OPPRETTET_AV)
values ('UNDER_ARBEID', 'Under arbeid', current_timestamp, 'MMA-8846');
insert into K_AVLEVERING_STATUS (K_AVLEVERING_STATUS, DEKODE, DATO_OPPRETTET, OPPRETTET_AV)
values ('OPPRETTET', 'Opprettet', current_timestamp, 'MMA-8846');
insert into K_AVLEVERING_STATUS (K_AVLEVERING_STATUS, DEKODE, DATO_OPPRETTET, OPPRETTET_AV)
values ('OVERSENDT', 'Overført til Nasjonalarkivet', current_timestamp, 'MMA-8846');
insert into K_AVLEVERING_STATUS (K_AVLEVERING_STATUS, DEKODE, DATO_OPPRETTET, OPPRETTET_AV)
values ('GODKJENT', 'Godkjent av Nasjonalarkivet', current_timestamp, 'MMA-8846');
insert into K_AVLEVERING_STATUS (K_AVLEVERING_STATUS, DEKODE, DATO_OPPRETTET, OPPRETTET_AV)
values ('AVVIST', 'Avvist av Nasjonalarkivet', current_timestamp, 'MMA-8846');
