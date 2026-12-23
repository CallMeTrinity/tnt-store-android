<?php

declare(strict_types=1);

namespace App\Migrations;

use Doctrine\DBAL\Schema\Schema;
use Doctrine\Migrations\AbstractMigration;

/**
 * Auto-generated Migration: Please modify to your needs!
 */
final class Version20261223184302 extends AbstractMigration
{
    public function getDescription(): string
    {
        return '';
    }

    public function up(Schema $schema): void
    {
        // this up() migration is auto-generated, please modify it to your needs
        $this->addSql('CREATE TABLE access_token (id BINARY(16) NOT NULL, token_hash VARCHAR(64) NOT NULL, last_used_at DATETIME NOT NULL, user_id BINARY(16) NOT NULL, UNIQUE INDEX UNIQ_B6A2DD68B3BC57DA (token_hash), INDEX IDX_B6A2DD68A76ED395 (user_id), PRIMARY KEY (id)) DEFAULT CHARACTER SET utf8mb4');
        $this->addSql('CREATE TABLE device (id BINARY(16) NOT NULL, device_id BINARY(16) NOT NULL, name VARCHAR(100) NOT NULL, apps JSON NOT NULL, updated_at DATETIME NOT NULL, user_id BINARY(16) NOT NULL, UNIQUE INDEX UNIQ_92FB68EA76ED39594A4C7D4 (user_id, device_id), INDEX IDX_92FB68EA76ED395 (user_id), PRIMARY KEY (id)) DEFAULT CHARACTER SET utf8mb4');
        $this->addSql('CREATE TABLE login_code (attempts SMALLINT NOT NULL, email VARCHAR(180) NOT NULL, code_hash VARCHAR(64) NOT NULL, expires_at DATETIME NOT NULL, PRIMARY KEY (email)) DEFAULT CHARACTER SET utf8mb4');
        $this->addSql('CREATE TABLE user_account (id BINARY(16) NOT NULL, email VARCHAR(180) NOT NULL, created_at DATETIME NOT NULL, UNIQUE INDEX UNIQ_253B48AEE7927C74 (email), PRIMARY KEY (id)) DEFAULT CHARACTER SET utf8mb4');
        $this->addSql('ALTER TABLE access_token ADD CONSTRAINT FK_B6A2DD68A76ED395 FOREIGN KEY (user_id) REFERENCES user_account (id) ON DELETE CASCADE');
        $this->addSql('ALTER TABLE device ADD CONSTRAINT FK_92FB68EA76ED395 FOREIGN KEY (user_id) REFERENCES user_account (id) ON DELETE CASCADE');
    }

    public function down(Schema $schema): void
    {
        // this down() migration is auto-generated, please modify it to your needs
        $this->addSql('ALTER TABLE access_token DROP FOREIGN KEY FK_B6A2DD68A76ED395');
        $this->addSql('ALTER TABLE device DROP FOREIGN KEY FK_92FB68EA76ED395');
        $this->addSql('DROP TABLE access_token');
        $this->addSql('DROP TABLE device');
        $this->addSql('DROP TABLE login_code');
        $this->addSql('DROP TABLE user_account');
    }
}
