"""Disposable PostgreSQL, random loopback port and one-use SCRAM credential."""
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import tempfile

import psycopg
from psycopg.rows import dict_row


class Cluster:
    def __init__(self):
        if os.geteuid() == 0:
            raise RuntimeError("Run as an unprivileged user")
        pg_config = shutil.which("pg_config")
        path = os.environ.get("PG_BINDIR")
        if not path and pg_config:
            path = subprocess.check_output([pg_config, "--bindir"], text=True).strip()
        if not path:
            raise RuntimeError("Set PG_BINDIR to the local PostgreSQL bin directory")
        self.bin = Path(path).resolve(strict=True)
        self.temp = tempfile.TemporaryDirectory(prefix="tactix-", dir="/tmp")
        self.root = Path(self.temp.name)
        self.data = self.root / "data"
        self.password = secrets.token_hex(32)
        with socket.socket() as sock:
            sock.bind(("127.0.0.1", 0))
            self.port = sock.getsockname()[1]
        self.env = {k: v for k, v in os.environ.items() if not k.startswith("PG")}
        self.started = False

    def command(self, tool, *args):
        subprocess.run([self.bin / tool, "-D", self.data, *args], env=self.env,
                       check=True, stdout=subprocess.DEVNULL, timeout=30)

    def start(self):
        # Never inherit libpq service definitions or remote connection settings.
        self.pg_env = {k: v for k, v in os.environ.items() if k.startswith("PG")}
        for key in self.pg_env:
            del os.environ[key]
        # Pass the one-use credential via an anonymous pipe, never a disk file or argv.
        subprocess.run(
            [self.bin / "initdb", "-D", self.data, "--no-locale", "-E", "UTF8",
             "-U", "postgres", "--auth=scram-sha-256", "--pwfile=/dev/stdin"],
            input=(self.password + "\n").encode("ascii"), env=self.env, check=True,
            stdout=subprocess.DEVNULL, timeout=30,
        )
        self.command("pg_ctl", "-l", self.root / "server.log", "-w", "-o",
                     f"-h 127.0.0.1 -p {self.port} -c unix_socket_directories=''", "start")
        self.started = True
        with self.connect() as c:
            for role in ("anon", "authenticated", "authenticator", "service_role"):
                c.execute(psycopg.sql.SQL("CREATE ROLE {} NOLOGIN").format(
                    psycopg.sql.Identifier(role)))
            c.execute("ALTER ROLE service_role BYPASSRLS")
            c.execute("CREATE ROLE installer NOLOGIN BYPASSRLS")
            c.execute("GRANT CREATE ON DATABASE postgres TO installer")
            c.execute("CREATE SCHEMA unrelated")
            c.execute("CREATE TABLE unrelated.sentinel (n integer)")
            c.execute("INSERT INTO unrelated.sentinel VALUES (1)")
            print("Isolated PostgreSQL", c.info.parameter_status("server_version"), flush=True)

    def connect(self):
        return psycopg.connect(host="127.0.0.1", user="postgres", dbname="postgres",
                               port=self.port, password=self.password, connect_timeout=3,
                               autocommit=True, sslmode="disable", row_factory=dict_row,
                               options="-c statement_timeout=6000 -c lock_timeout=4000")

    def close(self):
        if self.started:
            self.command("pg_ctl", "-m", "fast", "-w", "stop")
        os.environ.update(self.pg_env)
        self.temp.cleanup()
