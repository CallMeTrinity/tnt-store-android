<?php

declare(strict_types=1);

namespace App\Entity;

use App\Dto\ReportRequest;
use App\Repository\InstallReportRepository;
use Doctrine\DBAL\Types\Types;
use Doctrine\ORM\Mapping as ORM;
use Symfony\Bridge\Doctrine\Types\UuidType;
use Symfony\Component\Uid\Uuid;

/** Un échec d'installation signalé depuis l'app. Sans lien avec un compte ni adresse IP. */
#[ORM\Entity(repositoryClass: InstallReportRepository::class)]
#[ORM\Index(columns: ['created_at'])]
class InstallReport
{
    #[ORM\Id]
    #[ORM\Column(type: UuidType::NAME)]
    private Uuid $id;

    #[ORM\Column(length: 255)]
    private string $packageName;

    #[ORM\Column(length: 100)]
    private string $appVersion;

    #[ORM\Column(length: 50)]
    private string $error;

    #[ORM\Column(length: 500, nullable: true)]
    private ?string $detail;

    #[ORM\Column(length: 100)]
    private string $deviceModel;

    #[ORM\Column(type: Types::SMALLINT)]
    private int $androidApi;

    #[ORM\Column(length: 100)]
    private string $storeVersion;

    public function __construct(
        ReportRequest $request,
        #[ORM\Column(type: Types::DATETIME_IMMUTABLE)]
        private \DateTimeImmutable $createdAt,
    ) {
        $this->id = Uuid::v7();
        $this->packageName = $request->packageName;
        $this->appVersion = $request->appVersion;
        $this->error = $request->error;
        $this->detail = $request->detail;
        $this->deviceModel = $request->deviceModel;
        $this->androidApi = $request->androidApi;
        $this->storeVersion = $request->storeVersion;
    }

    public function getId(): Uuid
    {
        return $this->id;
    }

    public function getPackageName(): string
    {
        return $this->packageName;
    }

    public function getAppVersion(): string
    {
        return $this->appVersion;
    }

    public function getError(): string
    {
        return $this->error;
    }

    public function getDetail(): ?string
    {
        return $this->detail;
    }

    public function getDeviceModel(): string
    {
        return $this->deviceModel;
    }

    public function getAndroidApi(): int
    {
        return $this->androidApi;
    }

    public function getStoreVersion(): string
    {
        return $this->storeVersion;
    }

    public function getCreatedAt(): \DateTimeImmutable
    {
        return $this->createdAt;
    }
}
