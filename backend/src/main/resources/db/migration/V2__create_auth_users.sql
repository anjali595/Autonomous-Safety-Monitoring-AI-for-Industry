CREATE TABLE auth_users (
    email varchar(254) PRIMARY KEY,
    display_name varchar(100) NOT NULL,
    password_hash varchar(100) NOT NULL,
    created_at timestamp with time zone NOT NULL
);
