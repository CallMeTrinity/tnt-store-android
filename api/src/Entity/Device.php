<?php

declare(strict_types=1);

namespace App\Entity;

use App\Repository\DeviceRepository;
use Doctrine\DBAL\Types\Types;
use Doctrine\ORM\Mapping as ORM;
use Symfony\Bridge\Doctrine\Types\UuidType;
use Symfony\Component\Uid\Uuid;

/**
 * Un téléphone et les apps du catalogue qui y sont installées. L'app envoie
 * toujours la liste complète, qui remplace la précédente.
 *
 * @phpstan-type App array{packageName: string, versionName: string|null, versionCode: int}
 */
#[ORM\Entity(repositoryClass: DeviceRepository::class)]
#[ORM\UniqueConstraint(columns: ['user_id', 'device_id'])]
class Device
{
    #[ORM\Id]
    #[ORM\Column(type: UuidType::NAME)]
    private Uuid $id;

    /**
     * @param list<App> $apps
     */
    public function __construct(
        #[ORM\ManyToOne]
        #[ORM\JoinColumn(nullable: false, onDelete: 'CASCADE')]
        private User $user,

        /** Choisi par l'app. Unique par compte seulement : un téléphone peut changer de compte. */
        #[ORM\Column(type: UuidType::NAME)]
        private Uuid $deviceId,

        #[ORM\Column(length: 100)]
        private string $name,

        #[ORM\Column(type: Types::JSON)]
        private array $apps,

        #[ORM\Column(type: Types::DATETIME_IMMUTABLE)]
        private \DateTimeImmutable $updatedAt,
    ) {
        $this->id = Uuid::v7();
    }

    /**
     * @param list<App> $apps
     */
    public function update(string $name, array $apps, \DateTimeImmutable $now): void
    {
        $this->name = $name;
        $this->apps = $apps;
        $this->updatedAt = $now;
    }

    public function getId(): Uuid
    {
        return $this->id;
    }

    public function getUser(): User
    {
        return $this->user;
    }

    public function getDeviceId(): Uuid
    {
        return $this->deviceId;
    }

    public function getName(): string
    {
        return $this->name;
    }

    /**
     * @return list<App>
     */
    public function getApps(): array
    {
        return $this->apps;
    }

    public function getUpdatedAt(): \DateTimeImmutable
    {
        return $this->updatedAt;
    }
}
