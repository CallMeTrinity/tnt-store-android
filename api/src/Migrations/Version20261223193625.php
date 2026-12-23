<?php

declare(strict_types=1);

namespace App\Migrations;

use Doctrine\DBAL\Schema\Schema;
use Doctrine\Migrations\AbstractMigration;

/**
 * Auto-generated Migration: Please modify to your needs!
 */
final class Version20261223193625 extends AbstractMigration
{
    public function getDescription(): string
    {
        return '';
    }

    public function up(Schema $schema): void
    {
        // this up() migration is auto-generated, please modify it to your needs
        $this->addSql('CREATE TABLE install_report (id BINARY(16) NOT NULL, package_name VARCHAR(255) NOT NULL, app_version VARCHAR(100) NOT NULL, error VARCHAR(50) NOT NULL, detail VARCHAR(500) DEFAULT NULL, device_model VARCHAR(100) NOT NULL, android_api SMALLINT NOT NULL, store_version VARCHAR(100) NOT NULL, created_at DATETIME NOT NULL, INDEX IDX_B94C4A468B8E8428 (created_at), PRIMARY KEY (id)) DEFAULT CHARACTER SET utf8mb4');
    }

    public function down(Schema $schema): void
    {
        // this down() migration is auto-generated, please modify it to your needs
        $this->addSql('DROP TABLE install_report');
    }
}
