--
-- PostgreSQL database dump
--

\restrict mvWNlDaFGgqoWySvidp3u1Qx1aqvTZyD0Hc1lJVxMkbgjrzQ9Pm3G18kYk4JUDY

-- Dumped from database version 17.10
-- Dumped by pg_dump version 17.10

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: email_deliveries; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.email_deliveries (
    id uuid NOT NULL,
    job_id uuid NOT NULL,
    recipient character varying(255) NOT NULL,
    subject character varying(255) NOT NULL,
    delivered_at timestamp with time zone NOT NULL
);


--
-- Name: job_execution_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.job_execution_history (
    id uuid NOT NULL,
    job_id uuid NOT NULL,
    attempt_number integer NOT NULL,
    worker_id character varying(100) NOT NULL,
    started_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    finished_at timestamp with time zone,
    status character varying(20) DEFAULT 'PROCESSING'::character varying NOT NULL,
    error_message text,
    CONSTRAINT chk_execution_history_attempt CHECK ((attempt_number > 0)),
    CONSTRAINT chk_execution_history_error CHECK (((((status)::text = 'FAILED'::text) AND (error_message IS NOT NULL)) OR (((status)::text <> 'FAILED'::text) AND (error_message IS NULL)))),
    CONSTRAINT chk_execution_history_finished_at CHECK (((((status)::text = 'PROCESSING'::text) AND (finished_at IS NULL)) OR (((status)::text = ANY ((ARRAY['SUCCEEDED'::character varying, 'FAILED'::character varying])::text[])) AND (finished_at IS NOT NULL)))),
    CONSTRAINT chk_execution_history_status CHECK (((status)::text = ANY ((ARRAY['PROCESSING'::character varying, 'SUCCEEDED'::character varying, 'FAILED'::character varying])::text[])))
);


--
-- Name: job_recovery_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.job_recovery_history (
    id uuid NOT NULL,
    job_id uuid NOT NULL,
    recovery_action character varying(50) NOT NULL,
    previous_status character varying(30) NOT NULL,
    recovered_at timestamp with time zone NOT NULL
);


--
-- Name: jobs; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.jobs (
    id uuid NOT NULL,
    job_type character varying(50) NOT NULL,
    payload jsonb NOT NULL,
    status character varying(30) DEFAULT 'PENDING'::character varying NOT NULL,
    priority integer DEFAULT 0 NOT NULL,
    attempts integer DEFAULT 0 NOT NULL,
    max_attempts integer DEFAULT 3 NOT NULL,
    next_execution_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    locked_by character varying(100),
    locked_until timestamp with time zone,
    lock_token uuid,
    idempotency_key character varying(150),
    created_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at timestamp with time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
    completed_at timestamp with time zone,
    last_error text,
    CONSTRAINT chk_jobs_attempts CHECK (((attempts >= 0) AND (attempts <= max_attempts))),
    CONSTRAINT chk_jobs_completed_at CHECK (((((status)::text = 'COMPLETED'::text) AND (completed_at IS NOT NULL)) OR (((status)::text <> 'COMPLETED'::text) AND (completed_at IS NULL)))),
    CONSTRAINT chk_jobs_lock_fields CHECK (((((status)::text = 'PROCESSING'::text) AND (locked_by IS NOT NULL) AND (locked_until IS NOT NULL) AND (lock_token IS NOT NULL)) OR (((status)::text <> 'PROCESSING'::text) AND (locked_by IS NULL) AND (locked_until IS NULL) AND (lock_token IS NULL)))),
    CONSTRAINT chk_jobs_max_attempts CHECK ((max_attempts > 0)),
    CONSTRAINT chk_jobs_status CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'PROCESSING'::character varying, 'COMPLETED'::character varying, 'RETRY_WAIT'::character varying, 'DEAD'::character varying, 'CANCELLED'::character varying])::text[])))
);


--
-- Name: job_execution_history job_execution_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.job_execution_history
    ADD CONSTRAINT job_execution_history_pkey PRIMARY KEY (id);


--
-- Name: job_recovery_history job_recovery_history_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.job_recovery_history
    ADD CONSTRAINT job_recovery_history_pkey PRIMARY KEY (id);


--
-- Name: jobs jobs_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.jobs
    ADD CONSTRAINT jobs_pkey PRIMARY KEY (id);


--
-- Name: email_deliveries pk_email_deliveries; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_deliveries
    ADD CONSTRAINT pk_email_deliveries PRIMARY KEY (id);


--
-- Name: email_deliveries uk_email_deliveries_job_id; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_deliveries
    ADD CONSTRAINT uk_email_deliveries_job_id UNIQUE (job_id);


--
-- Name: job_execution_history uq_job_attempt; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.job_execution_history
    ADD CONSTRAINT uq_job_attempt UNIQUE (job_id, attempt_number);


--
-- Name: idx_execution_history_job_started; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_execution_history_job_started ON public.job_execution_history USING btree (job_id, started_at DESC);


--
-- Name: idx_jobs_expired_leases; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_jobs_expired_leases ON public.jobs USING btree (locked_until) WHERE ((status)::text = 'PROCESSING'::text);


--
-- Name: idx_jobs_idempotency_key; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX idx_jobs_idempotency_key ON public.jobs USING btree (idempotency_key) WHERE (idempotency_key IS NOT NULL);


--
-- Name: idx_jobs_pending_execution; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_jobs_pending_execution ON public.jobs USING btree (next_execution_at, priority DESC, created_at) WHERE ((status)::text = 'PENDING'::text);


--
-- Name: idx_jobs_status_created_at; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_jobs_status_created_at ON public.jobs USING btree (status, created_at DESC);


--
-- Name: idx_recovery_history_job_recovered; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_recovery_history_job_recovered ON public.job_recovery_history USING btree (job_id, recovered_at DESC);


--
-- Name: email_deliveries fk_email_deliveries_job; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.email_deliveries
    ADD CONSTRAINT fk_email_deliveries_job FOREIGN KEY (job_id) REFERENCES public.jobs(id);


--
-- Name: job_execution_history fk_execution_history_job; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.job_execution_history
    ADD CONSTRAINT fk_execution_history_job FOREIGN KEY (job_id) REFERENCES public.jobs(id);


--
-- Name: job_recovery_history fk_job_recovery_history_job; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.job_recovery_history
    ADD CONSTRAINT fk_job_recovery_history_job FOREIGN KEY (job_id) REFERENCES public.jobs(id);


--
-- PostgreSQL database dump complete
--

\unrestrict mvWNlDaFGgqoWySvidp3u1Qx1aqvTZyD0Hc1lJVxMkbgjrzQ9Pm3G18kYk4JUDY

