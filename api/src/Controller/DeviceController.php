<?php

declare(strict_types=1);

namespace App\Controller;

use App\Dto\DeviceSnapshot;
use App\Dto\InstalledApp;
use App\Entity\Device;
use App\Entity\User;
use App\Repository\DeviceRepository;
use Doctrine\DBAL\Exception\UniqueConstraintViolationException;
use Doctrine\ORM\EntityManagerInterface;
use Psr\Clock\ClockInterface;
use Symfony\Component\HttpFoundation\JsonResponse;
use Symfony\Component\HttpFoundation\Response;
use Symfony\Component\HttpKernel\Attribute\MapRequestPayload;
use Symfony\Component\HttpKernel\Exception\ConflictHttpException;
use Symfony\Component\Routing\Attribute\Route;
use Symfony\Component\Routing\Requirement\Requirement;
use Symfony\Component\Security\Http\Attribute\CurrentUser;
use Symfony\Component\Uid\Uuid;

#[Route('/v1/devices', format: 'json')]
final readonly class DeviceController
{
    private const int MAX_DEVICES = 20;

    public function __construct(
        private DeviceRepository $devices,
        private EntityManagerInterface $entityManager,
    ) {
    }

    #[Route('', methods: ['GET'])]
    public function list(#[CurrentUser] User $user): JsonResponse
    {
        return new JsonResponse(array_map(
            $this->normalize(...),
            $this->devices->findBy(['user' => $user], ['updatedAt' => 'DESC']),
        ));
    }

    /** Enregistre l'état complet d'un téléphone. Répéter la requête ne change rien. */
    #[Route('/{deviceId}', methods: ['PUT'], requirements: ['deviceId' => Requirement::UUID])]
    public function save(
        Uuid $deviceId,
        #[CurrentUser] User $user,
        #[MapRequestPayload] DeviceSnapshot $snapshot,
        ClockInterface $clock,
    ): JsonResponse {
        $apps = array_map(static fn (InstalledApp $app) => [
            'packageName' => $app->packageName,
            'versionName' => $app->versionName,
            'versionCode' => $app->versionCode,
        ], array_values($snapshot->apps));

        $device = $this->find($user, $deviceId);
        if (null !== $device) {
            $device->update($snapshot->name, $apps, $clock->now());
        } else {
            if ($this->devices->count(['user' => $user]) >= self::MAX_DEVICES) {
                throw new ConflictHttpException('Trop d\'appareils sur ce compte.');
            }
            $device = new Device($user, $deviceId, $snapshot->name, $apps, $clock->now());
            $this->entityManager->persist($device);
        }

        try {
            $this->entityManager->flush();
        } catch (UniqueConstraintViolationException $e) {
            // Deux premiers envois simultanés : l'app réessaiera.
            throw new ConflictHttpException('Appareil déjà en cours d\'enregistrement.', $e);
        }

        return new JsonResponse($this->normalize($device));
    }

    #[Route('/{deviceId}', methods: ['DELETE'], requirements: ['deviceId' => Requirement::UUID])]
    public function delete(Uuid $deviceId, #[CurrentUser] User $user): Response
    {
        $device = $this->find($user, $deviceId);
        if (null !== $device) {
            $this->entityManager->remove($device);
            $this->entityManager->flush();
        }

        return new Response(status: Response::HTTP_NO_CONTENT);
    }

    /** Toujours chercher avec le compte : l'appareil d'un autre reste introuvable. */
    private function find(User $user, Uuid $deviceId): ?Device
    {
        return $this->devices->findOneBy(['user' => $user, 'deviceId' => $deviceId]);
    }

    /**
     * @return array<string, mixed>
     */
    private function normalize(Device $device): array
    {
        return [
            'id' => $device->getDeviceId()->toRfc4122(),
            'name' => $device->getName(),
            'updatedAt' => $device->getUpdatedAt()->format(\DateTimeInterface::ATOM),
            'apps' => $device->getApps(),
        ];
    }
}
