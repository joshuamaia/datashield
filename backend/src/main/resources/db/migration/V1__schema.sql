create table user_preference (
    user_id    varchar(64) primary key,
    theme      varchar(10) not null check (theme in ('SYSTEM','LIGHT','DARK')),
    language   varchar(5)  not null check (language in ('PT_BR','EN_US')),
    updated_at timestamptz not null
);

create table detection_rule (
    id             uuid primary key,
    owner_id       varchar(64)  not null,
    name           varchar(120) not null,
    description    varchar(500),
    pattern        varchar(200) not null,
    field_hint     varchar(80),
    confidence     smallint     not null check (confidence between 1 and 100),
    classification varchar(20)  not null check (classification in ('PUBLIC','INTERNAL','CONFIDENTIAL','RESTRICTED')),
    enabled        boolean      not null,
    created_at     timestamptz  not null,
    updated_at     timestamptz  not null,
    version        bigint       not null
);
create index idx_detection_rule_owner on detection_rule (owner_id);

create table classification_rule (
    data_type        varchar(40)  primary key,
    level            varchar(20)  not null check (level in ('PUBLIC','INTERNAL','CONFIDENTIAL','RESTRICTED')),
    justification_pt varchar(500) not null,
    justification_en varchar(500) not null,
    updated_by       varchar(120) not null,
    updated_at       timestamptz  not null,
    version          bigint       not null
);

-- Metadata only: no column of any table receives detected values or file content.
create table analysis (
    id               uuid primary key,
    owner_id         varchar(64)  not null,
    source           varchar(10)  not null check (source in ('TEXT','FILE')),
    label            varchar(200),
    format           varchar(10)  not null,
    records          bigint       not null check (records >= 0),
    level            varchar(20)  not null check (level in ('PUBLIC','INTERNAL','CONFIDENTIAL','RESTRICTED')),
    justification_pt varchar(500) not null,
    justification_en varchar(500) not null,
    correlation_id   varchar(64),
    duration_ms      bigint       not null check (duration_ms >= 0),
    created_at       timestamptz  not null
);
create index idx_analysis_owner_created on analysis (owner_id, created_at desc);
create index idx_analysis_created on analysis (created_at desc);

create table analysis_summary (
    analysis_id     uuid primary key references analysis (id) on delete cascade,
    total           integer  not null check (total >= 0),
    confirmed       integer  not null check (confirmed >= 0),
    possible        integer  not null check (possible >= 0),
    protected_count integer  not null check (protected_count between 0 and total),
    by_type         jsonb    not null,
    by_level        jsonb    not null,
    techniques      jsonb    not null,
    initial_risk    smallint not null check (initial_risk between 0 and 100),
    residual_risk   smallint not null check (residual_risk between 0 and 100),
    check (confirmed + possible = total)
);

create table detection_finding_metadata (
    id              uuid primary key,
    analysis_id     uuid         not null references analysis (id) on delete cascade,
    data_type       varchar(40)  not null,
    line_number     integer      not null,
    column_number   integer      not null,
    field_name      varchar(80),
    confidence      smallint     not null check (confidence between 0 and 100),
    method          varchar(30)  not null,
    confirmed       boolean      not null,
    rule_id         varchar(80)  not null,
    suggested_level varchar(20)  not null,
    level           varchar(20)  not null,
    recommended     varchar(30)  not null,
    applied         varchar(30)  not null,
    override_reason varchar(500),
    overridden_by   varchar(120),
    overridden_at   timestamptz
);
create index idx_finding_analysis on detection_finding_metadata (analysis_id, line_number, column_number);

create table protection_policy (
    id              uuid primary key,
    owner_id        varchar(64)  not null,
    owner_name      varchar(120) not null,
    name            varchar(120) not null,
    description     varchar(500),
    content_version integer      not null check (content_version >= 1),
    priority        integer      not null check (priority between 0 and 1000),
    status          varchar(10)  not null check (status in ('DRAFT','ACTIVE','INACTIVE')),
    definition      jsonb        not null,
    created_at      timestamptz  not null,
    updated_at      timestamptz  not null,
    lock_version    bigint       not null
);
create index idx_policy_status on protection_policy (status, priority desc);

create table protection_policy_version (
    id              uuid primary key,
    policy_id       uuid         not null references protection_policy (id) on delete cascade,
    version_number  integer      not null,
    name            varchar(120) not null,
    priority        integer      not null,
    definition      jsonb        not null,
    changed_by      varchar(120) not null,
    created_at      timestamptz  not null,
    unique (policy_id, version_number)
);

create table processing_job (
    id                uuid primary key,
    owner_id          varchar(64)  not null,
    file_label        varchar(200),
    format            varchar(10)  not null,
    size_bytes        bigint       not null check (size_bytes >= 0),
    purpose           varchar(30)  not null,
    exposure          varchar(30)  not null,
    protect_unmatched boolean      not null,
    status            varchar(20)  not null,
    progress          smallint     not null check (progress between 0 and 100),
    processed_units   bigint       not null,
    total_units       bigint       not null,
    error_code        varchar(60),
    analysis_id       uuid references analysis (id) on delete set null,
    encryption_key_id uuid,
    policies          varchar(4000),
    correlation_id    varchar(64),
    created_at        timestamptz  not null,
    finished_at       timestamptz,
    expires_at        timestamptz
);
create index idx_job_owner_created on processing_job (owner_id, created_at desc);
create index idx_job_running on processing_job (owner_id) where status not in ('COMPLETED','FAILED','CANCELLED');
create index idx_job_expiration on processing_job (expires_at) where expires_at is not null;

create table risk_assessment (
    id            uuid primary key,
    owner_id      varchar(64) not null,
    analysis_id   uuid references analysis (id) on delete set null,
    exposure      varchar(30) not null,
    records       bigint      not null check (records >= 0),
    initial_score smallint    not null check (initial_score between 0 and 100),
    residual_score smallint   not null check (residual_score between 0 and 100),
    model_version varchar(20) not null,
    details       jsonb       not null,
    created_at    timestamptz not null
);
create index idx_risk_owner_created on risk_assessment (owner_id, created_at desc);

create table compliance_control (
    code              varchar(20)   primary key,
    principle         varchar(30)   not null,
    title_pt          varchar(200)  not null,
    title_en          varchar(200)  not null,
    description_pt    varchar(1000) not null,
    description_en    varchar(1000) not null,
    recommendation_pt varchar(1000) not null,
    recommendation_en varchar(1000) not null,
    legal_references  varchar(200)  not null,
    feature           varchar(40),
    check_key         varchar(40),
    enabled           boolean       not null,
    status            varchar(20)   not null check (status in ('NOT_ASSESSED','NOT_IMPLEMENTED','PARTIAL','IMPLEMENTED','NOT_APPLICABLE')),
    evidence          varchar(2000),
    updated_by        varchar(120)  not null,
    updated_at        timestamptz   not null,
    version           bigint        not null
);

create table compliance_assessment (
    id         uuid primary key,
    owner_id   varchar(64) not null,
    score      smallint    not null check (score between 0 and 100),
    results    jsonb       not null,
    created_at timestamptz not null
);
create index idx_compliance_created on compliance_assessment (created_at desc);

create table report_metadata (
    id         uuid primary key,
    owner_id   varchar(64)  not null,
    type       varchar(20)  not null,
    format     varchar(5)   not null,
    english    boolean      not null,
    title      varchar(200) not null,
    parameters jsonb        not null,
    created_at timestamptz  not null
);
create index idx_report_owner_created on report_metadata (owner_id, created_at desc);

create table audit_event (
    sequence_number bigint primary key,
    id              uuid         not null unique,
    occurred_at     timestamptz  not null,
    user_id         varchar(64)  not null,
    username        varchar(120) not null,
    operation       varchar(60)  not null,
    outcome         varchar(10)  not null check (outcome in ('SUCCESS','FAILURE','DENIED','CANCELLED')),
    correlation_id  varchar(64),
    processing_id   uuid,
    policy_version  varchar(4000),
    occurrences     integer,
    duration_ms     bigint,
    metadata        jsonb        not null,
    previous_hash   char(64)     not null unique,
    hash            char(64)     not null unique
);
create index idx_audit_occurred on audit_event (occurred_at desc);
create index idx_audit_operation on audit_event (operation, occurred_at desc);
create index idx_audit_processing on audit_event (processing_id) where processing_id is not null;

-- Append-only, first barrier: applies to every role, including the owner.
create function reject_audit_change() returns trigger language plpgsql as $$
begin
    raise exception 'audit_event is append-only';
end $$;
create trigger audit_event_append_only before update or delete on audit_event for each row execute function reject_audit_change();
create trigger audit_event_no_truncate before truncate on audit_event for each statement execute function reject_audit_change();

-- Second barrier: the application role never receives the privilege.
do $$
begin
    if exists (select 1 from pg_roles where rolname = '${appRole}') then
        grant usage on schema public to ${appRole};
        grant select, insert, update, delete on user_preference, detection_rule, classification_rule, analysis, analysis_summary,
            detection_finding_metadata, protection_policy, protection_policy_version, processing_job, risk_assessment,
            compliance_control, compliance_assessment, report_metadata to ${appRole};
        grant select, insert on audit_event to ${appRole};
    end if;
end $$;
